package hk.jiakan.tv;

import android.app.*;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.SystemClock;
import android.widget.Button;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.DecoderCounters;
import hk.jiakan.core.FutureFeatures.Programme;
import hk.jiakan.tv.demo.XmltvDemoActivity;
import hk.jiakan.tv.guide.*;
import hk.jiakan.tv.ui.ProgrammeDialog;
import hk.jiakan.tv.net.SafeHttp;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

/** Deterministic playback wiring plus separately reported short observations of external sources. */
@androidx.annotation.OptIn(markerClass=androidx.media3.common.util.UnstableApi.class)
final class XmltvLiveChecks {
    private int checks;private Instrumentation runner;private XmltvDemoActivity activity;private File folder;
    private void check(boolean condition,String message){checks++;if(!condition)throw new AssertionError(message);}
    private Object field(Object target,String name)throws Exception {java.lang.reflect.Field f=target.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(target);}
    private byte[] read(String name)throws IOException {try(InputStream in=new FileInputStream(new File(folder,name))){return XmltvParser.read(in,XmltvParser.MAX_DOWNLOAD,new SafeHttp.Request());}}
    private void configure(String json)throws Exception {
        runner.runOnMainSync(()->{try{activity.importConfiguration(json);}catch(Exception e){throw new RuntimeException(e);}});runner.waitForIdleSync();
    }
    private void clickLive(){runner.runOnMainSync(()->{try{((Button)field(activity,"watchLive")).performClick();}catch(Exception e){throw new RuntimeException(e);}});}
    private void choose(int i){runner.runOnMainSync(()->activity.selectChannel(i));runner.waitForIdleSync();}
    private boolean awaitOutput(long millis)throws Exception {
        long end=SystemClock.uptimeMillis()+millis;
        while(SystemClock.uptimeMillis()<end) {
            AtomicBoolean ready=new AtomicBoolean();
            runner.runOnMainSync(()->{try{
                ExoPlayer player=(ExoPlayer)field(field(activity,"playback"),"player");
                if(player!=null){DecoderCounters v=player.getVideoDecoderCounters(),a=player.getAudioDecoderCounters();
                    if(v!=null)v.ensureUpdated();if(a!=null)a.ensureUpdated();
                    ready.set(v!=null && v.renderedOutputBufferCount>2 && a!=null && a.renderedOutputBufferCount>2);}
            }catch(Exception e){throw new RuntimeException(e);}});
            if(ready.get())return true;SystemClock.sleep(100);
        }return false;
    }
    private void assertReleased(){runner.runOnMainSync(()->{try{check(field(field(activity,"playback"),"player")==null,"player was not released");}catch(Exception e){throw new RuntimeException(e);}});}
    private void screenshot(String name)throws IOException {
        Bitmap image=runner.getUiAutomation().takeScreenshot();if(image==null)throw new IOException("screenshot unavailable");
        try(OutputStream out=new FileOutputStream(new File(folder,name))){image.compress(Bitmap.CompressFormat.PNG,100,out);}finally{image.recycle();}
    }
    static int run(Instrumentation runner)throws Exception{return new XmltvLiveChecks().execute(runner);}
    private int execute(Instrumentation instrumentation)throws Exception {
        runner=instrumentation;folder=runner.getTargetContext().getFilesDir();
        String original=new String(read("channels.json"),StandardCharsets.UTF_8);
        byte[] snapshot=read("snapshot.xml");JSONObject fixture=new JSONObject(original);JSONArray channels=fixture.getJSONArray("channels");
        String base="http://10.0.2.2:18765";
        channels.getJSONObject(0).put("sources",new JSONArray()
            .put(new JSONObject().put("id","fixture-bad").put("type","http").put("url",base+"/missing.m3u8").put("priority",100).put("mimeType","application/x-mpegURL"))
            .put(new JSONObject().put("id","fixture-live").put("type","http").put("url",base+"/live.m3u8").put("priority",80).put("mimeType","application/x-mpegURL")));
        channels.getJSONObject(1).put("sources",new JSONArray());
        channels.getJSONObject(2).put("sources",new JSONArray().put(new JSONObject().put("id","fixture-third")
            .put("type","http").put("url",base+"/live.m3u8?channel=third").put("priority",80).put("mimeType","application/x-mpegURL")));
        activity=(XmltvDemoActivity)runner.startActivitySync(new Intent(runner.getTargetContext(),XmltvDemoActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        configure(fixture.toString());
        ((XmltvProgramGuide)field(activity,"guide")).importSnapshot(snapshot,new SafeHttp.Request());
        runner.runOnMainSync(activity::showCached);int[] saved={0};runner.runOnMainSync(()->saved[0]=activity.displayedCount());
        check(saved[0]>0,"guide cache missing");clickLive();check(awaitOutput(35000),"synthetic live video/audio failed");
        runner.runOnMainSync(()->{try{
            ExoPlayer player=(ExoPlayer)field(field(activity,"playback"),"player");
            check(player.getCurrentMediaItem().mediaId.equals(channels.getJSONObject(0).getString("id")),"wrong channel selected");
            check(player.getCurrentMediaItem().localConfiguration.uri.toString().endsWith("/live.m3u8"),"source failover not used");
            runner.callActivityOnPause(activity);runner.callActivityOnStop(activity);
        }catch(Exception e){throw new RuntimeException(e);}});assertReleased();
        runner.runOnMainSync(()->{runner.callActivityOnStart(activity);runner.callActivityOnResume(activity);});
        check(awaitOutput(15000),"foreground live did not resume");
        runner.runOnMainSync(activity::onBackPressed);assertReleased();
        runner.runOnMainSync(()->check(activity.displayedCount()==saved[0] && !activity.isShowingLive(),"return lost guide session"));
        choose(1);runner.runOnMainSync(()->{try{check(!((Button)field(activity,"watchLive")).isEnabled(),"empty channel can start playback");}catch(Exception e){throw new RuntimeException(e);}});
        choose(2);
        runner.runOnMainSync(()->{try{
            java.lang.reflect.Method open=XmltvDemoActivity.class.getDeclaredMethod("openExisting");open.setAccessible(true);open.invoke(activity);
        }catch(Exception e){throw new RuntimeException(e);}});runner.waitForIdleSync();
        runner.runOnMainSync(()->{try{
            ProgrammeDialog dialog=(ProgrammeDialog)field(activity,"dialog");java.lang.reflect.Method select=ProgrammeDialog.class.getDeclaredMethod("select",Programme.class);select.setAccessible(true);
            long now=System.currentTimeMillis();select.invoke(dialog,new Programme(channels.getJSONObject(2).getString("id"),"Fixture current programme",now-60000,now+60000));
        }catch(Exception e){throw new RuntimeException(e);}});
        check(awaitOutput(15000),"programme live callback did not play");
        runner.runOnMainSync(()->{try{
            ExoPlayer player=(ExoPlayer)field(field(activity,"playback"),"player");
            check(player.getCurrentMediaItem().mediaId.equals(channels.getJSONObject(2).getString("id")),"programme routed to wrong channel");
        }catch(Exception e){throw new RuntimeException(e);}});
        runner.runOnMainSync(activity::closeLive);assertReleased();
        configure(original);
        JSONArray observations=new JSONArray();JSONArray originals=new JSONObject(original).getJSONArray("channels");
        for(int i=0;i<originals.length();i++) {
            JSONObject c=originals.getJSONObject(i);choose(i);
            JSONObject result=new JSONObject().put("channelId",c.getString("id")).put("configuredSources",c.getJSONArray("sources").length());
            if(c.getJSONArray("sources").length()>0) {
                clickLive();boolean output=awaitOutput(40000);result.put("videoAndAudioOutput",output);
                if(output)screenshot("live-"+i+".png");
                result.put("events",activity.liveEvents());runner.runOnMainSync(activity::closeLive);
            }else result.put("videoAndAudioOutput",false).put("reason","no_catalog_source");
            observations.put(result);
        }
        JSONObject result=new JSONObject().put("assertions",checks).put("syntheticPassed",true).put("realSources",observations).put("householdTested",false);
        try(OutputStream out=new FileOutputStream(new File(folder,"live-result.json"))){out.write(result.toString(2).getBytes(StandardCharsets.UTF_8));}
        runner.runOnMainSync(activity::finish);return checks;
    }
}
