package hk.jiakan.tv;

import android.app.Instrumentation;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.SystemClock;
import android.widget.Button;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.DecoderCounters;
import hk.jiakan.tv.demo.XmltvDemoActivity;
import hk.jiakan.tv.guide.*;
import hk.jiakan.tv.net.SafeHttp;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** External batch observations; no private channels or addresses are built into the test APK. */
@androidx.annotation.OptIn(markerClass=androidx.media3.common.util.UnstableApi.class)
final class XmltvBatchChecks {
    private final Instrumentation runner;
    private final File folder;
    private XmltvDemoActivity activity;
    private int checks;
    private XmltvBatchChecks(Instrumentation runner){this.runner=runner;folder=runner.getTargetContext().getFilesDir();}
    private Object field(Object target,String name)throws Exception{java.lang.reflect.Field f=target.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(target);}
    private void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
    private byte[] read(String name)throws Exception{try(InputStream in=new FileInputStream(new File(folder,name))){return XmltvParser.read(in,XmltvParser.MAX_DOWNLOAD,new SafeHttp.Request());}}
    private void write(JSONObject result)throws Exception{try(OutputStream out=new FileOutputStream(new File(folder,"batch-result.json"))){out.write(result.toString(2).getBytes(StandardCharsets.UTF_8));}}
    private long[] counters()throws Exception{
        long[] state={0,0,0};Exception[] error={null};
        runner.runOnMainSync(()->{try{ExoPlayer p=(ExoPlayer)field(field(activity,"playback"),"player");
            if(p!=null){DecoderCounters v=p.getVideoDecoderCounters(),a=p.getAudioDecoderCounters();if(v!=null){v.ensureUpdated();state[0]=v.renderedOutputBufferCount;}if(a!=null){a.ensureUpdated();state[1]=a.renderedOutputBufferCount;}state[2]=p.getCurrentPosition();}
        }catch(Exception e){error[0]=e;}});if(error[0]!=null)throw error[0];return state;
    }
    private void screenshot(int index)throws Exception{
        Bitmap image=runner.getUiAutomation().takeScreenshot();if(image==null)throw new IOException("screenshot unavailable");
        try(OutputStream out=new FileOutputStream(new File(folder,"batch-"+index+".png"))){image.compress(Bitmap.CompressFormat.PNG,100,out);}finally{image.recycle();}
    }
    static int run(Instrumentation runner)throws Exception{return new XmltvBatchChecks(runner).execute();}
    private int execute()throws Exception{
        String json=new String(read("channels.json"),StandardCharsets.UTF_8);XmltvConfiguration config=XmltvConfiguration.parse(json);
        check(config.channels.size()>3,"batch requires a large external catalogue");
        activity=(XmltvDemoActivity)runner.startActivitySync(new Intent(runner.getTargetContext(),XmltvDemoActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        runner.runOnMainSync(()->{try{activity.importConfiguration(json);}catch(Exception e){throw new RuntimeException(e);}});runner.waitForIdleSync();
        ((XmltvProgramGuide)field(activity,"guide")).importSnapshot(read("snapshot.xml"),new SafeHttp.Request());
        JSONObject result=new JSONObject().put("catalogueChannels",config.channels.size()).put("mappedChannels",config.mappings.size()).put("householdTested",false);
        JSONArray observations=new JSONArray();result.put("channels",observations);write(result);
        try{
            for(int i=0;i<config.channels.size();i++){
                final int selected=i;runner.runOnMainSync(()->activity.selectChannel(selected));runner.waitForIdleSync();runner.runOnMainSync(activity::showCached);
                hk.jiakan.core.Channel c=config.channels.get(i);
                JSONObject row=new JSONObject().put("index",i).put("channelId",c.id).put("configuredSources",c.sources.size()).put("guideMapped",config.mappings.containsKey(c.id));
                runner.runOnMainSync(()->{try{
                    if(!config.mappings.containsKey(c.id))check(activity.displayedCount()==0 && activity.statusText().contains("暂无节目单映射"),"unmapped channel borrowed guide");
                    if(c.sources.isEmpty())check(!((Button)field(activity,"watchLive")).isEnabled(),"empty channel can play");
                }catch(Exception e){throw new RuntimeException(e);}});
                if(c.sources.isEmpty())row.put("videoAndAudioOutput",false).put("reason","no_experimental_source");
                else{
                    runner.runOnMainSync(()->{try{((Button)field(activity,"watchLive")).performClick();}catch(Exception e){throw new RuntimeException(e);}});
                    long started=SystemClock.uptimeMillis(),end=started+60000;long[] first={0,0,0};
                    while(SystemClock.uptimeMillis()<end){first=counters();if(first[0]>2 && first[1]>2)break;SystemClock.sleep(200);}
                    boolean output=first[0]>2 && first[1]>2;row.put("videoAndAudioOutput",output).put("startupMs",SystemClock.uptimeMillis()-started);
                    if(output){SystemClock.sleep(8000);long[] last=counters();row.put("renderedVideoFrames",last[0]).put("renderedAudioBuffers",last[1]).put("advancedMs",last[2]-first[2]).put("continuedOutput",last[0]>first[0] && last[1]>first[1] && last[2]>first[2]+4000);screenshot(i);}
                    row.put("events",activity.liveEvents());runner.runOnMainSync(activity::closeLive);
                }
                observations.put(row);result.put("completedChannels",observations.length()).put("assertions",checks);write(result);
                android.os.Bundle progress=new android.os.Bundle();progress.putString("stream","batch "+observations.length()+"/"+config.channels.size()+" "+c.id+" output="+row.optBoolean("videoAndAudioOutput")+"\n");runner.sendStatus(0,progress);
            }
            result.put("completed",true);write(result);return checks;
        }finally{runner.runOnMainSync(activity::finish);}
    }
}
