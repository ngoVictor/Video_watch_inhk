package hk.jiakan.tv.demo;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.*;
import android.widget.*;
import android.view.View;
import android.view.Gravity;
import android.view.WindowManager;
import androidx.media3.ui.PlayerView;
import hk.jiakan.core.Channel;
import hk.jiakan.core.FutureFeatures.Programme;
import hk.jiakan.tv.catalog.CatalogParser;
import hk.jiakan.tv.guide.*;
import hk.jiakan.tv.net.SafeHttp;
import hk.jiakan.tv.ui.GuidePresentation;
import hk.jiakan.tv.ui.ProgrammeDialog;
import hk.jiakan.tv.playback.PlaybackController;
import hk.jiakan.tv.diagnostics.EventLog;
import hk.jiakan.tv.BuildConfig;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/** Debug-only file-driven compatibility demo; no real channels are embedded in the APK. */
@androidx.annotation.OptIn(markerClass=androidx.media3.common.util.UnstableApi.class)
public final class XmltvDemoActivity extends Activity {
    private static final int CONFIG=10,SNAPSHOT=11;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private XmltvConfiguration configuration;
    private XmltvProgramGuide guide;
    private Spinner channels,days;
    private TextView status,source;
    private ArrayAdapter<String> rows;
    private SafeHttp.Request request;
    private Future<?> pending;
    private int generation;
    private ProgrammeDialog dialog;
    private List<Programme> displayed=Collections.emptyList();
    private Button refresh,cache,importXml,existing,watchLive;
    private FrameLayout livePanel;
    private TextView liveStatus,liveTitle;
    private PlaybackController playback;
    private Channel liveChannel;
    private boolean showingLive;
    private final EventLog liveLog=new EventLog();
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(28,16,28,12);box.setBackgroundColor(0xFF101C24);
        TextView title=text(BuildConfig.ON_DEVICE_DEMO?"混合来源 · App 内取流 Demo":"XMLTV 节目单 Demo",26);box.addView(title);
        box.addView(text("本地兼容性实验 · 香港时间 · 节目单与频道直播",15));
        LinearLayout buttons=new LinearLayout(this);
        button(buttons,"导入目录 JSON",()->pick(CONFIG));
        importXml=button(buttons,"导入 XML 快照",()->pick(SNAPSHOT));
        refresh=button(buttons,"在线刷新",()->load(true));
        box.addView(buttons);
        LinearLayout actions=new LinearLayout(this);
        cache=button(actions,"查看缓存",()->load(false));
        existing=button(actions,"节目单界面",this::openExisting);
        watchLive=button(actions,"看本频道直播",()->play(channel()));
        box.addView(actions);
        source=text("先导入生产端生成的 channels.json，再导入快照或在线刷新。",14);box.addView(source);
        LinearLayout selectors=new LinearLayout(this);
        channels=new Spinner(this);days=new Spinner(this);
        selectors.addView(channels,new LinearLayout.LayoutParams(0,dp(44),1));selectors.addView(days,new LinearLayout.LayoutParams(0,dp(44),1));
        days.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"今天","明天"}));
        box.addView(selectors);
        status=text("尚未导入目录。缓存仅保留于本次会话。",16);box.addView(status);
        ListView list=new ListView(this);rows=new ArrayAdapter<String>(this,android.R.layout.simple_list_item_1,new ArrayList<>()) {
            @Override public View getView(int position,View convert,android.view.ViewGroup parent) {
                TextView view=(TextView)super.getView(position,convert,parent);view.setTextColor(Color.WHITE);view.setTextSize(17);return view;
            }
        };
        list.setAdapter(rows);
        list.setOnItemClickListener((parent,view,index,id)->{
            Programme p=displayed.get(index);long now=System.currentTimeMillis();
            if(p.startUtcMillis<=now && now<p.endUtcMillis)play(channel());
            else Toast.makeText(this,p.startUtcMillis>now ? "这是节目预告，尚未播出" : "这个节目已结束，本 Demo 只支持频道直播",Toast.LENGTH_SHORT).show();
        });
        box.addView(list,new LinearLayout.LayoutParams(-1,0,1));createLivePanel(box);enable(false);
        AdapterView.OnItemSelectedListener selected=new AdapterView.OnItemSelectedListener(){
            @Override public void onItemSelected(AdapterView<?> p,View v,int position,long id){if(guide!=null){updateLiveButton();cancel();load(false);}}
            @Override public void onNothingSelected(AdapterView<?> p){}
        };
        channels.setOnItemSelectedListener(selected);days.setOnItemSelectedListener(selected);
    }
    private TextView text(String value,int size){TextView v=new TextView(this);v.setText(value);v.setTextSize(size);v.setTextColor(Color.WHITE);v.setPadding(0,3,0,3);return v;}
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    private Button button(LinearLayout parent,String title,Runnable action){Button b=new Button(this);b.setText(title);b.setTextSize(16);b.setAllCaps(false);b.setOnClickListener(v->action.run());parent.addView(b,new LinearLayout.LayoutParams(0,dp(48),1));return b;}
    private void enable(boolean value){for(Button b:new Button[]{refresh,cache,importXml,existing,watchLive})b.setEnabled(value);if(value)updateLiveButton();}
    private void updateLiveButton(){
        int count=channel().sources.size();watchLive.setEnabled(count>0);
        watchLive.setText(count>0 ? "看本频道直播 · "+count+" 条线路" : "暂无直播线路");
    }
    private void createLivePanel(View guideUi){
        FrameLayout root=new FrameLayout(this);root.addView(guideUi,new FrameLayout.LayoutParams(-1,-1));
        livePanel=new FrameLayout(this);livePanel.setBackgroundColor(Color.BLACK);
        PlayerView view=new PlayerView(this);view.setUseController(false);view.setFocusable(false);
        livePanel.addView(view,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout heading=new LinearLayout(this);heading.setPadding(dp(12),0,dp(12),0);heading.setBackgroundColor(0xCC101C24);
        liveTitle=text("频道直播",20);heading.addView(liveTitle,new LinearLayout.LayoutParams(0,-2,2));
        button(heading,"返回节目单",this::closeLive);button(heading,"重试直播",()->play(liveChannel));
        livePanel.addView(heading,new FrameLayout.LayoutParams(-1,dp(52),Gravity.TOP));
        liveStatus=text("",18);liveStatus.setPadding(dp(12),dp(8),dp(12),dp(8));liveStatus.setBackgroundColor(0xCC101C24);
        livePanel.addView(liveStatus,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
        playback=new PlaybackController(this,view,new PlaybackController.Listener(){
            @Override public void status(String value){liveStatus.setText(value);}
            @Override public void connected(){liveStatus.setText("直播已连接 · 返回可继续查看节目单");}
        },liveLog,BuildConfig.ON_DEVICE_DEMO?new OnDeviceSourcePreparation():hk.jiakan.tv.playback.SourcePreparation.direct());
        livePanel.setVisibility(View.GONE);root.addView(livePanel,new FrameLayout.LayoutParams(-1,-1));setContentView(root);
    }
    private void play(Channel selected){
        if(selected==null || selected.sources.isEmpty()){
            Toast.makeText(this,"该频道暂无直播线路；请导入含直播源的新版目录",Toast.LENGTH_LONG).show();return;
        }
        cancel();if(dialog!=null)dialog.dismiss();liveChannel=selected;showingLive=true;
        liveTitle.setText(selected.name+" · 直播");liveStatus.setText("正在连接直播…");livePanel.setVisibility(View.VISIBLE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);playback.tune(selected);
    }
    public void closeLive(){
        showingLive=false;playback.suspend();livePanel.setVisibility(View.GONE);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);watchLive.requestFocus();
    }
    public boolean isShowingLive(){return showingLive;}
    public String liveEvents(){return liveLog.snapshot();}
    private void pick(int code){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,code);}
    private void cancel(){generation++;if(request!=null)request.cancel();if(pending!=null)pending.cancel(true);}
    /** Also used by instrumented file-contract checks. Invalid input leaves the previous session intact. */
    public void importConfiguration(String json)throws Exception {
        XmltvConfiguration next=XmltvConfiguration.parse(json,BuildConfig.ON_DEVICE_DEMO);cancel();if(showingLive)closeLive();configuration=next;guide=new XmltvProgramGuide(next);
        List<String> names=new ArrayList<>();for(Channel c:next.channels)names.add(c.name);
        channels.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,names));enable(true);
        source.setText("来源："+next.url+" · "+next.channels.size()+" 个频道 · "+next.mappings.size()+" 个节目单映射");
        displayed=Collections.emptyList();rows.clear();status.setText("配置已导入。请选择导入快照或在线刷新；还没有缓存。");
    }
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(result!=RESULT_OK || data==null || data.getData()==null)return;
        if(code!=CONFIG && code!=SNAPSHOT)return;
        cancel();final int token=generation;final XmltvProgramGuide selected=guide;
        final SafeHttp.Request operation=new SafeHttp.Request();request=operation;
        status.setText("正在读取文件…");
        pending=worker.submit(()->{
            try(InputStream in=getContentResolver().openInputStream(data.getData())) {
                if(in==null)throw new IOException("文件不可读");
                byte[] bytes=XmltvParser.read(in,code==CONFIG ? CatalogParser.MAX_BYTES : XmltvParser.MAX_DOWNLOAD,operation);
                if(code==CONFIG) {
                    String json=new String(bytes,StandardCharsets.UTF_8);
                    XmltvConfiguration.parse(json,BuildConfig.ON_DEVICE_DEMO);operation.check();
                    main.post(()->{if(token==generation)try{importConfiguration(json);}catch(Exception e){status.setText(e.getMessage());}});
                } else {
                    if(selected==null)throw new IOException("请先导入目录");
                    selected.importSnapshot(bytes,operation);
                    main.post(()->{if(token==generation)load(false);});
                }
            } catch(Exception e){main.post(()->{if(token==generation)status.setText("导入失败："+e.getMessage()+"；原配置和缓存保留。");});}
        });
    }
    private Channel channel(){int index=channels.getSelectedItemPosition();return configuration.channels.get(Math.max(0,index));}
    private long day(){return GuidePresentation.dayStart(System.currentTimeMillis())+Math.max(0,days.getSelectedItemPosition())*GuidePresentation.DAY;}
    public void showCached(){load(false);}
    public void selectChannel(int index){channels.setSelection(index);}
    public int displayedCount(){return displayed.size();}
    public String statusText(){return status.getText().toString();}
    private void load(boolean online){
        if(guide==null)return;
        cancel();final int token=generation;final XmltvProgramGuide selected=guide;final Channel channel=channel();final long from=day();
        if(!selected.supports(channel.id)){
            displayed=Collections.emptyList();rows.clear();status.setText("该频道暂无节目单映射；有直播线路时可直接观看。");return;
        }
        if(!online){try{render(selected.cached(channel.id,from,from+GuidePresentation.DAY),from);}catch(Exception e){displayed=Collections.emptyList();rows.clear();status.setText(e.getMessage());}return;}
        final SafeHttp.Request operation=new SafeHttp.Request();request=operation;status.setText("正在下载并完整解析 XMLTV…");
        pending=worker.submit(()->{try{
            GuideService.Result result=selected.load(channel.id,from,from+GuidePresentation.DAY,operation,true);
            main.post(()->{if(token==generation)render(result,from);});
        }catch(Exception e){main.post(()->{if(token==generation)status.setText("在线刷新失败："+e.getMessage()+"；可导入已验证快照。");});}});
    }
    private void render(GuideService.Result result,long from){
        displayed=result.programmes;rows.clear();
        for(Programme p:displayed)rows.add(GuidePresentation.timeRange(p,from).replace('\n',' ')+"   "+p.title);
        rows.notifyDataSetChanged();
        status.setText(GuidePresentation.dateTitle(from,System.currentTimeMillis())+" · "+displayed.size()+" 条节目 · "+result.source+(result.stale ? " · 下载失败，显示旧缓存" : ""));
    }
    private void openExisting(){
        if(guide!=null && !guide.supports(channel().id)){status.setText("该频道暂无节目单映射；有直播线路时可直接观看。");return;}
        if(guide==null || !guide.hasCache()){status.setText("请先载入节目快照");return;}
        cancel();dialog=new ProgrammeDialog(this,channel(),guide,worker,new ProgrammeDialog.Listener(){
            @Override public void live(Channel c){play(c);}
            @Override public void replay(Programme p,Channel.Source s){}
        });dialog.show();
    }
    @Override public void onBackPressed(){if(showingLive)closeLive();else super.onBackPressed();}
    @Override protected void onStart(){super.onStart();if(showingLive && liveChannel!=null)playback.tune(liveChannel);}
    @Override protected void onStop(){if(playback!=null)playback.suspend();super.onStop();}
    @Override protected void onDestroy(){cancel();if(dialog!=null)dialog.dismiss();if(playback!=null)playback.suspend();worker.shutdownNow();super.onDestroy();}
}
