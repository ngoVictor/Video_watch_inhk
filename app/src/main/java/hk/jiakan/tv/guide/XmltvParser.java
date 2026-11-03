package hk.jiakan.tv.guide;

import hk.jiakan.core.FutureFeatures.Programme;
import hk.jiakan.tv.net.SafeHttp;
import java.io.*;
import java.time.OffsetDateTime;
import java.time.format.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import javax.xml.parsers.SAXParserFactory;
import org.xml.sax.*;
import org.xml.sax.ext.DefaultHandler2;

/** Streaming XMLTV adapter. Only explicitly mapped programmes are retained. */
public final class XmltvParser {
    public static final int MAX_DOWNLOAD=8*1024*1024,MAX_XML=32*1024*1024;
    private static final DateTimeFormatter TIME=DateTimeFormatter.ofPattern("uuuuMMddHHmmss xx",Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT);
    public static final class Snapshot {
        private final Map<String,List<Programme>> rows;
        Snapshot(Map<String,List<Programme>> rows) {
            Map<String,List<Programme>> copy=new HashMap<>();
            for(Map.Entry<String,List<Programme>> e:rows.entrySet()) copy.put(e.getKey(),Collections.unmodifiableList(e.getValue()));
            this.rows=Collections.unmodifiableMap(copy);
        }
        public List<Programme> query(String id,long from,long until) {
            List<Programme> result=new ArrayList<>();
            for(Programme p:rows.getOrDefault(id,Collections.emptyList()))
                if(p.startUtcMillis<until && p.endUtcMillis>from)result.add(p);
            return result;
        }
    }
    private XmltvParser() {}
    public static byte[] read(InputStream in,int limit,SafeHttp.Request request) throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buffer=new byte[8192];int n;
        while((n=in.read(buffer))!=-1) {request.check();if(n>limit-out.size())throw new IOException("内容超过大小限制");out.write(buffer,0,n);}
        request.check();return out.toByteArray();
    }
    public static Snapshot parse(byte[] bytes,Map<String,String> mappings,SafeHttp.Request request) throws IOException {
        request.check();if(bytes.length>MAX_DOWNLOAD)throw new IOException("XMLTV 下载过大");
        Handler handler=new Handler(mappings,request);
        try(InputStream raw=new ByteArrayInputStream(bytes);
            InputStream decoded=bytes.length>=2 && (bytes[0]&255)==31 && (bytes[1]&255)==139 ? new GZIPInputStream(raw) : raw;
            InputStream bounded=new FilterInputStream(decoded) {
                private int count,matched;
                private final byte[] forbidden={'<','!','E','N','T','I','T','Y'};
                private void scan(int value)throws IOException {
                    if(value==0)throw new IOException("XMLTV 须兼容 UTF-8");
                    matched=value==forbidden[matched] ? matched+1 : value=='<' ? 1 : 0;
                    if(matched==forbidden.length)throw new IOException("不接受 XML 实体定义");
                }
                private void accept(int n)throws IOException {request.check();if(n>0 && (count+=n)>MAX_XML)throw new IOException("XMLTV 解压后过大");}
                @Override public int read()throws IOException{int v=in.read();accept(v<0 ? 0 : 1);if(v>=0)scan(v);return v;}
                @Override public int read(byte[] b,int off,int len)throws IOException{int n=in.read(b,off,len);accept(n);for(int i=0;i<n;i++)scan(b[off+i]&255);return n;}
            }) {
            SAXParserFactory factory=SAXParserFactory.newInstance();factory.setNamespaceAware(false);
            XMLReader reader=factory.newSAXParser().getXMLReader();
            reader.setFeature("http://xml.org/sax/features/external-general-entities",false);
            reader.setFeature("http://xml.org/sax/features/external-parameter-entities",false);
            reader.setProperty("http://xml.org/sax/properties/lexical-handler",handler);
            reader.setEntityResolver(handler);reader.setContentHandler(handler);reader.setErrorHandler(handler);
            InputSource input=new InputSource(bounded);input.setEncoding("UTF-8");
            reader.parse(input);request.check();return handler.finish();
        } catch(IOException e){throw e;} catch(Exception e){request.check();throw new IOException("XMLTV 解析失败："+e.getMessage(),e);}
    }
    private static long time(String value) throws SAXException {
        try {return OffsetDateTime.parse(value,TIME).toInstant().toEpochMilli();}
        catch(Exception e){throw new SAXException("节目时间须有效且带时区",e);}
    }
    private static final class Handler extends DefaultHandler2 {
        final Map<String,String> reverse=new HashMap<>();
        final Map<String,List<Programme>> rows=new HashMap<>();
        final Set<String> declarations=new HashSet<>(),seen=new HashSet<>();
        final SafeHttp.Request request;
        int depth;String channel;long start,end;StringBuilder title;boolean readingTitle;
        Handler(Map<String,String> mappings,SafeHttp.Request request) {
            this.request=request;
            for(Map.Entry<String,String> e:mappings.entrySet()){reverse.put(e.getValue(),e.getKey());rows.put(e.getKey(),new ArrayList<>());}
        }
        @Override public void startDTD(String n,String p,String s)throws SAXException{if(!"tv".equals(n))throw new SAXException("DOCTYPE 须为 tv");}
        @Override public InputSource resolveEntity(String p,String s){return new InputSource(new StringReader(""));}
        @Override public InputSource resolveEntity(String n,String p,String base,String s){return new InputSource(new StringReader(""));}
        @Override public void error(SAXParseException e)throws SAXException{throw e;}
        @Override public void fatalError(SAXParseException e)throws SAXException{throw e;}
        @Override public void startElement(String uri,String local,String name,Attributes a)throws SAXException {
            try {request.check();}catch(IOException e){throw new SAXException(e);}
            depth++;
            if(depth==1 && !"tv".equals(name))throw new SAXException("XMLTV 根节点须为 tv");
            if(depth==2 && "channel".equals(name))declarations.add(a.getValue("id"));
            if(depth==2 && "programme".equals(name)) {
                channel=reverse.get(a.getValue("channel"));start=time(a.getValue("start"));end=time(a.getValue("stop"));
                if(end<=start)throw new SAXException("节目结束须晚于开始");title=null;
            }
            if(depth==3 && "title".equals(name) && channel!=null && title==null){title=new StringBuilder();readingTitle=true;}
        }
        @Override public void characters(char[] ch,int offset,int length)throws SAXException {
            if(readingTitle){if(title.length()+length>4096)throw new SAXException("节目标题过长");title.append(ch,offset,length);}
        }
        @Override public void endElement(String uri,String local,String name)throws SAXException {
            if(depth==3 && "title".equals(name))readingTitle=false;
            if(depth==2 && "programme".equals(name)) {
                if(channel!=null) {
                    String text=title==null ? "" : title.toString().trim();
                    if(text.isEmpty())throw new SAXException("节目缺少标题");
                    String key=channel+'\0'+start+'\0'+end+'\0'+text;
                    if(seen.add(key))rows.get(channel).add(new Programme(channel,text,start,end));
                }
                channel=null;title=null;readingTitle=false;
            }
            depth--;
        }
        Snapshot finish()throws IOException {
            if(!declarations.containsAll(reverse.keySet()))throw new IOException("XMLTV 缺少指定频道声明");
            Comparator<Programme> order=Comparator.comparingLong((Programme p)->p.startUtcMillis)
                    .thenComparingLong(p->p.endUtcMillis).thenComparing(p->p.title);
            for(List<Programme> list:rows.values())list.sort(order);
            return new Snapshot(rows);
        }
    }
}
