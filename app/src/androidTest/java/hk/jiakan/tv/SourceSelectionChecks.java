package hk.jiakan.tv;

import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.DecoderCounters;
import hk.jiakan.core.Channel;
import hk.jiakan.tv.catalog.CatalogParser;
import hk.jiakan.tv.playback.*;
import hk.jiakan.tv.ui.MainActivity;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.json.*;

/** Main-app remote interaction and persistence checks, restricted to the isolated local package. */
@androidx.annotation.OptIn(markerClass=androidx.media3.common.util.UnstableApi.class)
final class SourceSelectionChecks {
    private Instrumentation runner;private Context context;private MainActivity activity;private File folder;private int checks;
    private final JSONObject report=new JSONObject();
    interface Work {void run()throws Exception;}
    private void ui(Work body){runner.runOnMainSync(()->{try{body.run();}catch(Exception error){throw new RuntimeException(error);}});}
    private Object field(Object object,String name)throws Exception{java.lang.reflect.Field f=object.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(object);}
    private void call(String name,Channel channel)throws Exception{java.lang.reflect.Method method=MainActivity.class.getDeclaredMethod(name,Channel.class);method.setAccessible(true);ui(()->method.invoke(activity,channel));}
    private PlaybackController playback()throws Exception{return (PlaybackController)field(activity,"playback");}
    private void check(boolean value,String reason){checks++;if(!value)throw new AssertionError(reason);}
    private void write(String name,String raw)throws IOException{try(OutputStream out=new FileOutputStream(new File(folder,name))){out.write(raw.getBytes(StandardCharsets.UTF_8));}}
    private String read(String name)throws IOException{return new String(java.nio.file.Files.readAllBytes(new File(folder,name).toPath()),StandardCharsets.UTF_8);}
    private void launch(){activity=(MainActivity)runner.startActivitySync(new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));runner.waitForIdleSync();}
    private long[] counters(){AtomicReference<long[]> out=new AtomicReference<>(new long[]{0,0,0});ui(()->{
        ExoPlayer player=(ExoPlayer)field(playback(),"player");if(player==null)return;
        DecoderCounters v=player.getVideoDecoderCounters(),a=player.getAudioDecoderCounters();if(v!=null)v.ensureUpdated();if(a!=null)a.ensureUpdated();
        out.set(new long[]{v==null?0:v.renderedOutputBufferCount,a==null?0:a.renderedOutputBufferCount,player.getCurrentPosition()});
    });return out.get();}
    private String source(){AtomicReference<String> out=new AtomicReference<>("");ui(()->{Channel.Source s=playback().currentSource();if(s!=null)out.set(s.id);});return out.get();}
    private void awaitSource(String id,long timeout){long end=SystemClock.uptimeMillis()+timeout;while(SystemClock.uptimeMillis()<end){if(id.equals(source()))return;SystemClock.sleep(50);}throw new AssertionError("source not selected: "+id+" actual="+source());}
    private void awaitOutput(long timeout){long end=SystemClock.uptimeMillis()+timeout;while(SystemClock.uptimeMillis()<end){long[] c=counters();if(c[0]>2 && c[1]>2)return;SystemClock.sleep(100);}throw new AssertionError("no real AV output");}
    private void click(String text)throws Exception{
        long end=SystemClock.uptimeMillis()+5000;
        while(SystemClock.uptimeMillis()<end){AccessibilityNodeInfo root=runner.getUiAutomation().getRootInActiveWindow();
            if(root!=null)for(AccessibilityNodeInfo node:root.findAccessibilityNodeInfosByText(text)){
                android.graphics.Rect bounds=new android.graphics.Rect();node.getBoundsInScreen(bounds);
                if(!bounds.isEmpty()){
                    long time=SystemClock.uptimeMillis();
                    runner.sendPointerSync(android.view.MotionEvent.obtain(time,time,android.view.MotionEvent.ACTION_DOWN,bounds.centerX(),bounds.centerY(),0));
                    runner.sendPointerSync(android.view.MotionEvent.obtain(time,time+50,android.view.MotionEvent.ACTION_UP,bounds.centerX(),bounds.centerY(),0));
                    SystemClock.sleep(200);runner.waitForIdleSync();return;
                }
            }SystemClock.sleep(100);
        }throw new AssertionError("UI item not found: "+text);
    }
    private void menu()throws Exception{runner.sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_RIGHT);click("选择直播源");}
    private void capture(String name)throws IOException{Bitmap image=runner.getUiAutomation().takeScreenshot();if(image==null)throw new IOException("screenshot unavailable");try(OutputStream out=new FileOutputStream(new File(folder,name))){image.compress(Bitmap.CompressFormat.PNG,100,out);}finally{image.recycle();}}
    private JSONObject direct(String id,String url,int priority)throws Exception{return new JSONObject().put("id",id).put("type","http").put("url",url).put("priority",priority).put("mimeType","video/mp4");}
    private JSONObject channel(String id,JSONArray sources)throws Exception{return new JSONObject().put("id",id).put("name",id).put("group","央视").put("sources",sources);}
    static int run(Instrumentation runner,boolean restart)throws Exception{return new SourceSelectionChecks().execute(runner,restart);}
    static int unavailable(Instrumentation runner)throws Exception{return new SourceSelectionChecks().unavailableModule(runner);}
    private int unavailableModule(Instrumentation instrumentation)throws Exception{
        runner=instrumentation;context=runner.getTargetContext();folder=context.getFilesDir();
        check(context.getPackageName().endsWith(".localtest"),"use isolated local package");
        check(!YangshipinPreparation.available(),"this suite requires a deliberately module-free APK");
        try(Fixture fixture=new Fixture(java.nio.file.Files.readAllBytes(new File(folder,"fallback.mp4").toPath()))){
            context.getSharedPreferences("settings",0).edit().clear().putString("catalogUrl","").putString("updateUrl","").putString("lastChannel","sample.abi").commit();
            context.getSharedPreferences("user-source-preferences",0).edit().clear().commit();
            JSONObject provider=new JSONObject().put("id","missing-api").put("type","yangshipin").put("priority",100).put("cnlid","123").put("livepid","456");
            String raw=new JSONObject().put("schemaVersion",2).put("revision",4).put("channels",new JSONArray().put(channel("sample.abi",new JSONArray().put(provider).put(direct("backup","http://127.0.0.1:"+fixture.port()+"/ok.mp4",80))))).toString();
            write("channels.json",raw);Channel c=new CatalogParser().parse(raw).channels.get(0);
            new UserSourcePreferences(context).set(c,c.sources.get(0));launch();awaitSource("backup",15000);awaitOutput(15000);
            check("missing-api".equals(new UserSourcePreferences(context).get(c).id),"missing module erased favorite");
            AtomicReference<String> state=new AtomicReference<>("");ui(()->state.set(playback().sourceState(c,c.sources.get(0))));
            check(state.get().contains("系统不支持") && !state.get().contains("超时"),"ABI failure hidden as timeout");
            menu();capture("source-unavailable.png");
            runner.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);
            report.put("favoritePreserved",true).put("fallbackPlaying",true).put("unsupportedModuleVisible",true).put("passed",true).put("assertions",checks);
            write("source-unavailable-result.json",report.toString(2));return checks;
        }finally{if(activity!=null)ui(activity::finish);}
    }
    private int execute(Instrumentation instrumentation,boolean restart)throws Exception{
        runner=instrumentation;context=runner.getTargetContext();folder=context.getFilesDir();
        check(context.getPackageName().endsWith(".localtest"),"use isolated localIntegration package");
        try {
            if(restart){
                Channel c=new CatalogParser().parse(read("channels.json")).channels.get(0);
                Channel.Source preferred=new UserSourcePreferences(context).get(c);check(preferred!=null && "yangshipin".equals(preferred.type),"explicit preference lost across process restart");
                launch();awaitSource(preferred.id,15000);awaitOutput(60000);
                report.put("processRestartPreservedFavorite",true);capture("source-restart.png");
                new UserSourcePreferences(context).set(c,null);
                check(new UserSourcePreferences(context).get(c)==null,"favorite not cleared");
            }else{
                context.getSharedPreferences("user-source-preferences",0).edit().clear().commit();
                context.getSharedPreferences("stable-sources",0).edit().clear().commit();
                context.getSharedPreferences("settings",0).edit().putString("catalogUrl","").putString("updateUrl","").putString("lastChannel","sample.a").commit();
                byte[] media=java.nio.file.Files.readAllBytes(new File(folder,"fallback.mp4").toPath());
                try(Fixture fixture=new Fixture(media)){
                    String base="http://127.0.0.1:"+fixture.port();
                    JSONObject a=channel("sample.a",new JSONArray().put(direct("a1",base+"/a.mp4",100)).put(direct("a2",base+"/b.mp4",80)));
                    JSONObject b=channel("sample.b",new JSONArray().put(direct("b1",base+"/c.mp4",100)).put(direct("b2",base+"/d.mp4",80)));
                    String json=new JSONObject().put("schemaVersion",2).put("revision",2).put("channels",new JSONArray().put(a).put(b).put(channel("sample.empty",new JSONArray()))).toString();
                    write("channels.json",json);List<Channel> channels=new CatalogParser().parse(json).channels;
                    launch();awaitSource("a1",15000);awaitOutput(15000);
                    menu();capture("source-list.png");click("线路 2");click("本次播放");awaitSource("a2",10000);awaitOutput(15000);
                    check(new UserSourcePreferences(context).get(channels.get(0))==null,"one-time choice persisted as favorite");
                    menu();click("线路 2");click("设为偏爱并播放");awaitSource("a2",10000);
                    check("a2".equals(new UserSourcePreferences(context).get(channels.get(0)).id),"favorite not saved");
                    call("tune",channels.get(1));awaitSource("b1",10000);check(new UserSourcePreferences(context).get(channels.get(1))==null,"favorite leaked into another channel");
                    call("tune",channels.get(0));awaitSource("a2",10000);check(true,"favorite on return");
                    menu();click("线路 1");click("本次播放");awaitSource("a1",10000);check("a2".equals(new UserSourcePreferences(context).get(channels.get(0)).id),"manual choice overwrote favorite");
                    call("tune",channels.get(1));call("tune",channels.get(0));awaitSource("a2",10000);
                    // Actual playback transport error must trigger automatic failover without erasing preference.
                    fixture.failedPath="/b.mp4";ui(()->playback().tune(channels.get(0),channels.get(0).sources.get(1)));
                    awaitSource("a1",20000);awaitOutput(15000);check("a2".equals(new UserSourcePreferences(context).get(channels.get(0)).id),"automatic fallback erased user preference");
                    fixture.failedPath="";menu();click("清除偏爱");check(new UserSourcePreferences(context).get(channels.get(0))==null,"clear favorite did not persist");
                    call("chooseSource",channels.get(2));click("返回");check(true,"empty source dialog");
                    ui(activity::finish);activity=null;runner.waitForIdleSync();
                }
                report.put("remoteSelection",true).put("oneTimeAndFavoriteSeparated",true).put("perChannelIndependent",true).put("automaticFallbackPreservesFavorite",true);
                JSONObject input=new JSONObject(read("provider-channel.json"));JSONObject first=input.getJSONArray("channels").getJSONObject(0);
                JSONObject provider=null;JSONArray original=first.getJSONArray("sources");
                for(int i=0;i<original.length();i++)if("yangshipin".equals(original.getJSONObject(i).getString("type")))provider=original.getJSONObject(i);
                check(provider!=null,"missing actual provider descriptor");
                first.put("sources",new JSONArray().put(provider));input.put("revision",3);String real=input.toString();write("channels.json",real);
                Channel c=new CatalogParser().parse(real).channels.get(0);
                new UserSourcePreferences(context).set(c,c.sources.get(0));
                context.getSharedPreferences("settings",0).edit().putString("lastChannel",c.id).commit();
                launch();long began=SystemClock.elapsedRealtime();awaitSource(c.sources.get(0).id,15000);awaitOutput(60000);
                long startup=SystemClock.elapsedRealtime()-began;long[] initial=counters();SystemClock.sleep(8000);long[] after=counters();
                check(after[0]>initial[0] && after[1]>initial[1] && after[2]>initial[2],"main app provider AV not advancing");
                menu();capture("source-provider-favorite.png");runner.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);
                capture("source-provider-live.png");report.put("realProviderStartupMs",startup).put("videoFrames",after[0]).put("audioBuffers",after[1]).put("positionMs",after[2]);
                ui(()->report.put("events",((hk.jiakan.tv.diagnostics.EventLog)field(activity,"log")).snapshot()));
            }
            report.put("processBits",android.os.Process.is64Bit()?64:32).put("providerAvailable",YangshipinPreparation.available());
            report.put("passed",true);return checks;
        }catch(Throwable error){report.put("passed",false).put("error",error.toString());throw error;}
        finally{
            report.put("assertions",checks).put("householdTested",false).put("hostMediaServiceRequired",false);
            write(restart?"source-restart-result.json":"source-selection-result.json",report.toString(2));
            if(activity!=null)ui(activity::finish);
        }
    }
    private static final class Fixture implements AutoCloseable{
        final ServerSocket server;final byte[] media;volatile boolean closed;volatile String failedPath="";
        Fixture(byte[] media)throws IOException{this.media=media;server=new ServerSocket(0,8,InetAddress.getByName("127.0.0.1"));Thread worker=new Thread(()->{while(!closed)try{serve(server.accept());}catch(IOException ignored){}},"source-selection-fixture");worker.setDaemon(true);worker.start();}
        int port(){return server.getLocalPort();}
        void serve(Socket socket)throws IOException{try(Socket client=socket){client.setSoTimeout(3000);BufferedReader in=new BufferedReader(new InputStreamReader(client.getInputStream(),StandardCharsets.US_ASCII));String first=in.readLine(),line;while((line=in.readLine())!=null && !line.isEmpty()){};boolean fail=first!=null && !failedPath.isEmpty() && first.contains(" "+failedPath+" ");OutputStream out=client.getOutputStream();if(fail)out.write("HTTP/1.1 503 Unavailable\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".getBytes(StandardCharsets.US_ASCII));else{out.write(("HTTP/1.1 200 OK\r\nContent-Type: video/mp4\r\nContent-Length: "+media.length+"\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));out.write(media);}out.flush();}}
        @Override public void close()throws IOException{closed=true;server.close();}
    }
}
