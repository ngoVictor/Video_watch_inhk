package hk.jiakan.tv.playback;

import android.content.Context;
import android.content.SharedPreferences;
import hk.jiakan.core.Channel;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.json.JSONObject;

/** Explicit user intent; independent of the expiring automatic stability hints. */
public final class UserSourcePreferences {
    private final SharedPreferences prefs;
    public UserSourcePreferences(Context context){prefs=context.getSharedPreferences("user-source-preferences",Context.MODE_PRIVATE);}
    public Channel.Source get(Channel channel){
        String raw=prefs.getString(channel.id,"");if(raw.isEmpty())return null;
        Channel.Source match=match(channel,raw);
        if(match==null)prefs.edit().remove(channel.id).apply();
        return match;
    }
    public void set(Channel channel,Channel.Source source){
        if(source==null){prefs.edit().remove(channel.id).apply();return;}
        String value=encode(source);
        if(match(channel,value)==null)throw new IllegalArgumentException("线路不在当前频道目录中");
        prefs.edit().putString(channel.id,value).apply();
    }
    static String encode(Channel.Source source){
        try{return new JSONObject().put("sourceId",source.id).put("identity",digest(source.configurationIdentity())).toString();}
        catch(Exception error){throw new IllegalStateException(error);}
    }
    static Channel.Source match(Channel channel,String raw){
        try{
            JSONObject value=new JSONObject(raw);String id=value.getString("sourceId"),hash=value.getString("identity");
            for(Channel.Source source:channel.sources)if(source.id.equals(id) && digest(source.configurationIdentity()).equals(hash))return source;
        }catch(Exception invalid){return null;}
        return null;
    }
    private static String digest(String value){
        try{StringBuilder out=new StringBuilder();for(byte item:MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)))out.append(String.format(java.util.Locale.ROOT,"%02x",item&255));return out.toString();}
        catch(Exception error){throw new IllegalStateException(error);}
    }
}
