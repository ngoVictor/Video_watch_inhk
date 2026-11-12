package hk.jiakan.tv.playback;

import android.os.Handler;
import android.os.Looper;
import hk.jiakan.core.Channel;
import hk.jiakan.tv.playback.SourcePreparation;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import org.json.JSONObject;

/** App-process bridge. No host service, embedded channel list, or credentials. */
public final class YangshipinPreparation implements SourcePreparation {
    private static final ExecutorService WORKERS=Executors.newFixedThreadPool(2);
    private static final boolean AVAILABLE;
    static { boolean loaded;try{System.loadLibrary("jiakan_ysp_demo");loaded=true;}catch(LinkageError error){loaded=false;}AVAILABLE=loaded; }
    private static native String nativeOpen(String json);
    private static native void nativeClose(int port);
    public static boolean available(){return AVAILABLE;}
    private final Handler main=new Handler(Looper.getMainLooper());
    private Operation current;
    private Future<?> pending;
    @Override public void open(Channel.Source source,Callback callback) {
        close();
        if("http".equals(source.type)){callback.ready(source.url);return;}
        if(!AVAILABLE){callback.failed("native_unavailable");return;}
        Operation operation=new Operation();current=operation;
        pending=WORKERS.submit(()->{
            try {
                String config=new JSONObject().put("ch","selected").put("cnlid",source.cnlid).put("livepid",source.livepid).toString();
                JSONObject result=new JSONObject(nativeOpen(config));
                if(!result.has("port"))throw new IOException("native_start_failed");
                int port=result.getInt("port");
                if(!operation.attach(port)){nativeClose(port);return;}
                String uri="http://127.0.0.1:"+port+"/live/selected.m3u8";
                String playlist=new String(operation.get(uri,256*1024),StandardCharsets.UTF_8);
                if(!playlist.startsWith("#EXTM3U"))throw new IOException("invalid_playlist");
                String segment=null;
                for(String line:playlist.split("\n"))if(!line.trim().isEmpty() && !line.startsWith("#")){segment=line.trim();break;}
                if(segment==null || !segment.startsWith("http://127.0.0.1:"+port+"/segment/"))throw new IOException("invalid_segment");
                // Prime the same on-device pipeline; this is not a separate host preprocessing step.
                operation.get(segment,24*1024*1024);
                main.post(()->{if(current==operation && !operation.cancelled)callback.ready(uri);});
            } catch(Exception | LinkageError failure) {
                operation.close();
                String reason=failure instanceof SocketTimeoutException?"provider_timeout":"region_restricted".equals(failure.getMessage())?"region_restricted":"native_start_failed".equals(failure.getMessage())?"native_start_failed":"provider_failed";
                main.post(()->{if(current==operation)callback.failed(reason);});
            }
        });
    }
    @Override public void close() {
        Operation previous=current;current=null;
        if(previous!=null)previous.close();
        if(pending!=null){pending.cancel(true);pending=null;}
    }
    public int activePort(){Operation operation=current;return operation==null?0:operation.port;}
    private static final class Operation {
        volatile boolean cancelled;volatile int port;private HttpURLConnection connection;
        synchronized boolean attach(int value){if(cancelled)return false;port=value;return true;}
        byte[] get(String uri,int max)throws IOException {
            HttpURLConnection http=(HttpURLConnection)new URL(uri).openConnection();
            http.setConnectTimeout(2000);http.setReadTimeout(30_000);http.setInstanceFollowRedirects(false);
            synchronized(this){if(cancelled)throw new InterruptedIOException();connection=http;}
            try {
                int status=http.getResponseCode();
                if(status!=200)throw new IOException(status==403?"region_restricted":"provider_failed");
                try(InputStream in=http.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                    byte[] chunk=new byte[32768];int count;
                    while((count=in.read(chunk))!=-1){if(cancelled)throw new InterruptedIOException();if(out.size()+count>max)throw new IOException("media_too_large");out.write(chunk,0,count);}
                    return out.toByteArray();
                }
            }finally{http.disconnect();synchronized(this){if(connection==http)connection=null;}}
        }
        void close(){HttpURLConnection http;int handle;synchronized(this){cancelled=true;http=connection;connection=null;handle=port;port=0;}if(http!=null)http.disconnect();if(handle!=0)nativeClose(handle);}
    }
}
