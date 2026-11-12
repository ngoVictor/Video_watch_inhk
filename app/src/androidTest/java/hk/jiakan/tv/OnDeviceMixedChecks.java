package hk.jiakan.tv;

import android.app.*;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.SystemClock;
import android.widget.Button;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.DecoderCounters;
import hk.jiakan.tv.demo.XmltvDemoActivity;
import hk.jiakan.tv.demo.OnDeviceSourcePreparation;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.json.*;

/** Device-local actual provider observation plus separately identified lifecycle assertions. */
@androidx.annotation.OptIn(markerClass=androidx.media3.common.util.UnstableApi.class)
final class OnDeviceMixedChecks {
    private Instrumentation runner;private XmltvDemoActivity activity;private File folder;private int checks;
    private final JSONObject result=new JSONObject();
    private Object field(Object target,String name)throws Exception {java.lang.reflect.Field f=target.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(target);}
    private interface Checked {void run()throws Exception;}
    private void ui(Checked body){runner.runOnMainSync(()->{try{body.run();}catch(Exception e){throw new RuntimeException(e);}});}
    private void check(boolean value,String why){checks++;if(!value)throw new AssertionError(why);}
    private void configure(String json){ui(()->activity.importConfiguration(json));runner.waitForIdleSync();}
    private void play(){ui(()->((Button)field(activity,"watchLive")).performClick());}
    private OnDeviceSourcePreparation preparation()throws Exception{return (OnDeviceSourcePreparation)field(field(activity,"playback"),"preparation");}
    private long[] counters(){AtomicReference<long[]> out=new AtomicReference<>(new long[]{0,0,0});ui(()->{
        ExoPlayer player=(ExoPlayer)field(field(activity,"playback"),"player");
        if(player!=null){DecoderCounters v=player.getVideoDecoderCounters(),a=player.getAudioDecoderCounters();if(v!=null)v.ensureUpdated();if(a!=null)a.ensureUpdated();
            out.set(new long[]{v==null?0:v.renderedOutputBufferCount,a==null?0:a.renderedOutputBufferCount,player.getCurrentPosition()});}
    });return out.get();}
    private boolean awaitOutput(long timeout){long end=SystemClock.uptimeMillis()+timeout;while(SystemClock.uptimeMillis()<end){long[] c=counters();if(c[0]>2 && c[1]>2)return true;SystemClock.sleep(100);}return false;}
    private void released(){ui(()->{check(field(field(activity,"playback"),"player")==null,"player retained");check(preparation().activePort()==0,"provider session retained");});}
    private boolean portClosed(int port){try(Socket socket=new Socket()){socket.connect(new InetSocketAddress("127.0.0.1",port),250);return false;}catch(IOException expected){return true;}}
    static int run(Instrumentation runner)throws Exception{return new OnDeviceMixedChecks().execute(runner);}
    private int execute(Instrumentation instrumentation)throws Exception {
        runner=instrumentation;folder=runner.getTargetContext().getFilesDir();
        try {
            check(BuildConfig.ON_DEVICE_DEMO,"requires explicit on-device Debug build");
            runner.getTargetContext().getSharedPreferences("stable-sources",0).edit().clear().commit();
            String original=new String(java.nio.file.Files.readAllBytes(new File(folder,"channels.json").toPath()),StandardCharsets.UTF_8);
            JSONObject config=new JSONObject(original);JSONObject channel=config.getJSONArray("channels").getJSONObject(0);
            JSONObject provider=null;JSONArray sources=channel.getJSONArray("sources");
            for(int i=0;i<sources.length();i++)if("yangshipin".equals(sources.getJSONObject(i).getString("type")))provider=sources.getJSONObject(i);
            check(provider!=null,"missing provider descriptor");
            channel.put("sources",new JSONArray().put(new JSONObject().put("id","unreachable-direct").put("type","http").put("url","http://127.0.0.1:9/missing.m3u8").put("priority",100).put("mimeType","application/x-mpegURL")).put(provider));
            activity=(XmltvDemoActivity)runner.startActivitySync(new Intent(runner.getTargetContext(),XmltvDemoActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            configure(config.toString());long started=SystemClock.elapsedRealtime();play();
            check(awaitOutput(65_000),"direct failure did not reach real on-device provider AV: "+activity.liveEvents());
            result.put("firstOutputMs",SystemClock.elapsedRealtime()-started);
            long[] first=counters();SystemClock.sleep(8000);long[] later=counters();
            check(later[0]>first[0] && later[1]>first[1] && later[2]>first[2],"AV did not continue advancing");
            result.put("realProviderVideoFrames",later[0]).put("realProviderAudioBuffers",later[1]).put("positionMs",later[2]).put("events",activity.liveEvents());
            ui(()->{check(activity.liveEvents().contains("source_prepared type=yangshipin"),"provider not selected");});
            Bitmap image=runner.getUiAutomation().takeScreenshot();if(image!=null){try(OutputStream out=new FileOutputStream(new File(folder,"ondevice-live.png"))){image.compress(Bitmap.CompressFormat.PNG,100,out);}finally{image.recycle();}}
            final int[] port={0};ui(()->port[0]=preparation().activePort());check(port[0]>0,"not a device-local bridge");
            ui(activity::closeLive);released();SystemClock.sleep(500);check(portClosed(port[0]),"bridge listener remained open");

            // Start a cold preparation, then leave before media is ready. Its late callback must be ignored.
            channel.put("sources",new JSONArray().put(provider));configure(config.toString());play();SystemClock.sleep(200);
            ui(activity::closeLive);released();SystemClock.sleep(2500);released();
            result.put("preparationCancellation",true);

            play();check(awaitOutput(55_000),"restart after cancellation failed: "+activity.liveEvents());
            ui(()->{runner.callActivityOnPause(activity);runner.callActivityOnStop(activity);});released();
            ui(()->{runner.callActivityOnStart(activity);runner.callActivityOnResume(activity);});
            check(awaitOutput(55_000),"foreground resume failed: "+activity.liveEvents());
            ui(activity::closeLive);released();
            result.put("backgroundResume",true);

            // Offline sample is a fault-injection fixture, not a second live-quality observation.
            byte[] sample=java.nio.file.Files.readAllBytes(new File(folder,"fallback.mp4").toPath());
            try(Fixture fixture=new Fixture(sample)) {
                JSONObject preferred=new JSONObject(provider.toString()).put("priority",100);
                JSONObject backup=new JSONObject().put("id","offline-backup-fixture").put("type","http")
                        .put("url","http://127.0.0.1:"+fixture.port()+"/sample.mp4").put("priority",80).put("mimeType","video/mp4");
                channel.put("sources",new JSONArray().put(preferred).put(backup));configure(config.toString());play();
                int activePort=0;long end=SystemClock.uptimeMillis()+5000;
                while(activePort==0 && SystemClock.uptimeMillis()<end){final int[] value={0};ui(()->value[0]=preparation().activePort());activePort=value[0];SystemClock.sleep(10);}
                check(activePort>0,"provider preparation did not open a session");
                java.lang.reflect.Method stop=OnDeviceSourcePreparation.class.getDeclaredMethod("nativeClose",int.class);stop.setAccessible(true);stop.invoke(null,activePort);
                check(awaitOutput(55_000),"provider failure did not fall back to direct media");
                check(activity.liveEvents().contains("source_prepared type=http source=offline-backup-fixture"),"backup was not selected");
                ui(activity::closeLive);released();
                result.put("providerToDirectFaultInjection",true).put("backupFixture","recorded AVC/AAC sample, not live quality evidence");
            }
            result.put("passed",true);return checks;
        }catch(Throwable error){result.put("passed",false).put("error",error.toString());if(activity!=null)result.put("events",activity.liveEvents());throw error;}
        finally {
            result.put("assertions",checks).put("householdTested",false).put("hostMediaServiceRequired",false);
            try(OutputStream out=new FileOutputStream(new File(folder,"ondevice-result.json"))){out.write(result.toString(2).getBytes(StandardCharsets.UTF_8));}
            if(activity!=null)ui(activity::finish);
        }
    }
    private static final class Fixture implements AutoCloseable {
        private final ServerSocket server;private final byte[] media;private volatile boolean closed;
        Fixture(byte[] media)throws IOException {
            this.media=media;server=new ServerSocket(0,8,InetAddress.getByName("127.0.0.1"));
            Thread thread=new Thread(()->{while(!closed){try{serve(server.accept());}catch(IOException ignored){}}},"ondevice-media-fixture");thread.setDaemon(true);thread.start();
        }
        int port(){return server.getLocalPort();}
        private void serve(Socket socket)throws IOException {
            try(Socket client=socket){client.setSoTimeout(3000);BufferedReader in=new BufferedReader(new InputStreamReader(client.getInputStream(),StandardCharsets.US_ASCII));
                String line;while((line=in.readLine())!=null && !line.isEmpty()){}
                OutputStream out=client.getOutputStream();out.write(("HTTP/1.1 200 OK\r\nContent-Type: video/mp4\r\nContent-Length: "+media.length+"\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));out.write(media);out.flush();}
        }
        @Override public void close()throws IOException{closed=true;server.close();}
    }
}
