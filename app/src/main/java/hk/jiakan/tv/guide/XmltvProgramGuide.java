package hk.jiakan.tv.guide;

import hk.jiakan.core.Channel;
import hk.jiakan.core.FutureFeatures.Programme;
import hk.jiakan.tv.net.SafeHttp;
import java.io.IOException;
import java.net.URI;
import java.util.*;

/** Session cache shared by all mapped channels; no playback or replay state. */
public final class XmltvProgramGuide implements GuideService {
    public interface Loader {byte[] load(String url,SafeHttp.Request request)throws Exception;}
    private static final class Entry {
        final XmltvParser.Snapshot snapshot;final String source;final boolean stale;
        Entry(XmltvParser.Snapshot s,String source,boolean stale){snapshot=s;this.source=source;this.stale=stale;}
    }
    private final XmltvConfiguration config;private final Loader loader;
    private volatile Entry entry;
    public XmltvProgramGuide(XmltvConfiguration config){this(config,(url,r)->SafeHttp.bytes(url,XmltvParser.MAX_DOWNLOAD,r));}
    public XmltvProgramGuide(XmltvConfiguration config,Loader loader){this.config=config;this.loader=loader;}
    @Override public boolean supports(String id){return config.mappings.containsKey(id);}
    public boolean hasCache(){return entry!=null;}
    public void importSnapshot(byte[] bytes,SafeHttp.Request request)throws IOException {
        XmltvParser.Snapshot parsed=XmltvParser.parse(bytes,config.mappings,request);
        request.commit(()->entry=new Entry(parsed,"XMLTV · 导入快照（未验证 App 在线下载）",false));
    }
    public Result cached(String id,long from,long until)throws IOException {
        new GuideWindow(from,until);
        if(!supports(id))return new Result(Collections.emptyList(),false,"该频道暂无节目单映射");
        Entry current=entry;
        if(current==null)throw new IOException("没有缓存，请先导入 XML 或在线刷新");
        return new Result(current.snapshot.query(id,from,until),current.stale,current.source);
    }
    @Override public Result load(String id,long from,long until,SafeHttp.Request request,boolean refresh)throws Exception {
        request.check();new GuideWindow(from,until);
        if(!supports(id))return new Result(Collections.emptyList(),false,"该频道暂无节目单映射");
        if(!refresh && hasCache())return cached(id,from,until);
        try {
            XmltvParser.Snapshot parsed=XmltvParser.parse(loader.load(config.url,request),config.mappings,request);
            if(parsed.query(id,from,until).isEmpty())throw new IOException("新快照在所选日期没有该频道节目");
            String label="XMLTV · 在线 · "+URI.create(config.url).getHost();
            request.commit(()->entry=new Entry(parsed,label,false));
            return cached(id,from,until);
        } catch(Exception e) {
            request.check();Entry old=entry;if(old==null)throw e;
            request.commit(()->entry=new Entry(old.snapshot,old.source,true));
            return cached(id,from,until);
        }
    }
    @Override public List<Channel.Source> resolve(Programme programme,SafeHttp.Request request)throws IOException {
        request.check();return Collections.emptyList();
    }
}
