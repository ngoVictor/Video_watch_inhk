package hk.jiakan.tv.ui;

import android.app.Activity;
import android.app.AlertDialog;
import hk.jiakan.core.Channel;

/** Remote-friendly source choice scoped to one channel; never exposes media URLs. */
public final class SourceSelectionDialog {
    public interface Listener {void play(Channel.Source source);void favorite(Channel.Source source);void automatic();}
    private SourceSelectionDialog(){}
    public static AlertDialog show(Activity activity,Channel channel,Channel.Source current,Channel.Source favorite,Listener listener){
        return show(activity,channel,current,favorite,source->"",listener);
    }
    public static AlertDialog show(Activity activity,Channel channel,Channel.Source current,Channel.Source favorite,java.util.function.Function<Channel.Source,String> state,Listener listener){
        if(channel.sources.isEmpty())return new AlertDialog.Builder(activity).setTitle(channel.name).setMessage("该频道暂无可用直播源").setPositiveButton("返回",null).show();
        String[] labels=new String[channel.sources.size()+1];
        for(int i=0;i<channel.sources.size();i++){
            Channel.Source source=channel.sources.get(i);
            String detail=state.apply(source);
            labels[i]=(same(source,current)?"▶ ":"")+(same(source,favorite)?"★ ":"")+label(source,i)+(detail.isEmpty()?"":"\n"+detail);
        }
        labels[channel.sources.size()]=favorite==null?"自动选择直播源":"清除偏爱，恢复自动选择";
        return new AlertDialog.Builder(activity).setTitle(channel.name+" · 选择直播源").setItems(labels,(dialog,index)->{
            if(index==channel.sources.size()){listener.automatic();return;}
            Channel.Source source=channel.sources.get(index);
            new AlertDialog.Builder(activity).setTitle(label(source,index)).setItems(new String[]{"本次播放","设为偏爱并播放"},(detail,action)->{
                if(action==1)listener.favorite(source);listener.play(source);
            }).setNegativeButton("返回",(d,w)->show(activity,channel,current,favorite,state,listener)).show();
        }).setNegativeButton("返回",null).show();
    }
    private static String label(Channel.Source source,int index){
        return ("yangshipin".equals(source.type)?"央视频":"直播地址")+" · 线路 "+(index+1)
                +("http".equals(source.type) && !source.upstream.isEmpty()?" · "+source.upstream:"");
    }
    private static boolean same(Channel.Source a,Channel.Source b){return b!=null && a.id.equals(b.id) && a.configurationIdentity().equals(b.configurationIdentity());}
}
