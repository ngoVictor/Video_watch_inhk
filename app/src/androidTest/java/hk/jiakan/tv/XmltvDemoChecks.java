package hk.jiakan.tv;

import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.os.SystemClock;
import android.net.Uri;
import hk.jiakan.core.Channel;
import hk.jiakan.core.FutureFeatures.Programme;
import hk.jiakan.tv.demo.XmltvDemoActivity;
import hk.jiakan.tv.guide.*;
import hk.jiakan.tv.net.SafeHttp;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

/** Cross-repository real-data checks. Files are provided externally, never embedded. */
final class XmltvDemoChecks {
    private int checks;
    private void check(boolean value,String message){checks++;if(!value)throw new AssertionError(message);}
    private byte[] read(File file,int max)throws IOException {
        try(InputStream in=new FileInputStream(file)){return XmltvParser.read(in,max,new SafeHttp.Request());}
    }
    private void screenshot(Instrumentation runner,File file)throws IOException {
        SystemClock.sleep(500);Bitmap image=runner.getUiAutomation().takeScreenshot();
        if(image==null)throw new IOException("No emulator screenshot");
        try(OutputStream out=new FileOutputStream(file)){image.compress(Bitmap.CompressFormat.PNG,100,out);}finally{image.recycle();}
    }
    static int run(Instrumentation runner)throws Exception{return new XmltvDemoChecks().execute(runner);}
    private void fileResult(XmltvDemoActivity activity,int code,File file) {
        try {
            java.lang.reflect.Method method=XmltvDemoActivity.class.getDeclaredMethod("onActivityResult",int.class,int.class,Intent.class);
            method.setAccessible(true);method.invoke(activity,code,Activity.RESULT_OK,new Intent().setData(Uri.fromFile(file)));
        }catch(Exception e){throw new RuntimeException(e);}
    }
    private int execute(Instrumentation runner)throws Exception {
        Context context=runner.getTargetContext();File folder=context.getFilesDir();
        String json=new String(read(new File(folder,"channels.json"),2*1024*1024),StandardCharsets.UTF_8);
        byte[] xml=read(new File(folder,"snapshot.xml"),XmltvParser.MAX_DOWNLOAD);
        JSONObject reference=new JSONObject(new String(read(new File(folder,"reference.json"),2*1024*1024),StandardCharsets.UTF_8));
        XmltvConfiguration config=XmltvConfiguration.parse(json);
        long day=LocalDate.parse(reference.getString("date")).atStartOfDay(ZoneId.of("Asia/Hong_Kong")).toInstant().toEpochMilli();
        XmltvParser.Snapshot parsed=XmltvParser.parse(xml,config.mappings,new SafeHttp.Request());
        int total=0;
        for(Channel c:config.channels) {
            List<Programme> rows=parsed.query(c.id,day,day+86400000L);JSONArray expected=reference.getJSONObject("channels").getJSONArray(c.id);
            check(rows.size()==expected.length(),c.id+" Python/Android row count differs");total+=rows.size();
            for(int i=0;i<rows.size();i++) {
                Programme p=rows.get(i);JSONObject e=expected.getJSONObject(i);
                check(p.title.equals(e.getString("title")),"programme title differs");
                check(p.startUtcMillis==e.getLong("startUtcMillis") && p.endUtcMillis==e.getLong("endUtcMillis"),"programme time differs");
                check(p.replayId.isEmpty() && p.officialReplayUrl.isEmpty(),"XMLTV enabled replay");
            }
        }
        XmltvProgramGuide offline=new XmltvProgramGuide(config,(url,r)->{throw new IOException("fixture offline");});
        offline.importSnapshot(xml,new SafeHttp.Request());
        GuideService.Result fallback=offline.load(config.channels.get(0).id,day,day+86400000,new SafeHttp.Request(),true);
        check(fallback.stale && !fallback.programmes.isEmpty(),"failed request erased cache");
        JSONObject result=new JSONObject().put("date",reference.getString("date")).put("matchedProgrammes",total).put("channels",config.channels.size());
        XmltvDemoActivity activity=(XmltvDemoActivity)runner.startActivitySync(new Intent(context,XmltvDemoActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        runner.runOnMainSync(()->fileResult(activity,10,new File(folder,"channels.json")));
        long limit=SystemClock.uptimeMillis()+10000;
        while(SystemClock.uptimeMillis()<limit) {
            boolean[] ready={false};runner.runOnMainSync(()->{try{java.lang.reflect.Field f=XmltvDemoActivity.class.getDeclaredField("guide");f.setAccessible(true);ready[0]=f.get(activity)!=null;}catch(Exception e){throw new RuntimeException(e);}});
            if(ready[0])break;SystemClock.sleep(50);
        }
        runner.waitForIdleSync();runner.runOnMainSync(()->fileResult(activity,11,new File(folder,"snapshot.xml")));
        limit=SystemClock.uptimeMillis()+10000;
        while(SystemClock.uptimeMillis()<limit) {
            int[] count={0};runner.runOnMainSync(()->count[0]=activity.displayedCount());if(count[0]>0)break;SystemClock.sleep(50);
        }
        for(int i=0;i<config.channels.size();i++) {
            final int index=i;runner.runOnMainSync(()->{activity.selectChannel(index);activity.showCached();});runner.waitForIdleSync();
            int expected=reference.getJSONObject("channels").getJSONArray(config.channels.get(i).id).length();
            runner.runOnMainSync(()->check(activity.displayedCount()==expected,"demo UI row count differs: "+activity.statusText()));
        }
        runner.runOnMainSync(()->{
            try{activity.importConfiguration("{}");throw new AssertionError("invalid import accepted");}catch(JSONException expected){}catch(Exception other){throw new RuntimeException(other);}
            activity.showCached();check(activity.displayedCount()>0,"bad configuration erased current session");
        });
        runner.runOnMainSync(()->{
            try{java.lang.reflect.Field f=XmltvDemoActivity.class.getDeclaredField("refresh");f.setAccessible(true);((android.widget.Button)f.get(activity)).performClick();}
            catch(Exception e){throw new RuntimeException(e);}
        });
        limit=SystemClock.uptimeMillis()+35000;
        String[] onlineStatus={""};
        while(SystemClock.uptimeMillis()<limit) {
            runner.runOnMainSync(()->onlineStatus[0]=activity.statusText());
            if(!onlineStatus[0].contains("正在下载"))break;SystemClock.sleep(100);
        }
        check(!onlineStatus[0].contains("正在下载"),"online task exceeded deadline");
        result.put("androidOnline",onlineStatus[0].contains("XMLTV · 在线") && !onlineStatus[0].contains("失败"))
                .put("onlineStatus",onlineStatus[0]);
        screenshot(runner,new File(folder,"demo-screen.png"));
        runner.runOnMainSync(()->{
            try{java.lang.reflect.Method method=XmltvDemoActivity.class.getDeclaredMethod("openExisting");method.setAccessible(true);method.invoke(activity);}
            catch(Exception e){throw new RuntimeException(e);}
        });runner.waitForIdleSync();screenshot(runner,new File(folder,"existing-guide-screen.png"));
        result.put("assertions",checks);
        try(OutputStream out=new FileOutputStream(new File(folder,"demo-result.json"))){out.write(result.toString(2).getBytes(StandardCharsets.UTF_8));}
        return checks;
    }
}
