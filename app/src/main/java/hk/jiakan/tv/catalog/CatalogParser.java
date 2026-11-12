package hk.jiakan.tv.catalog;

import hk.jiakan.core.Channel;
import static hk.jiakan.tv.data.JsonFields.*;
import hk.jiakan.tv.net.SafeHttp;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class CatalogParser {
    public static final int MAX_BYTES = 2 * 1024 * 1024;
    public Catalog parse(String json) throws JSONException { return parse(json,false,false); }
    public Catalog parseBundled(String json) throws JSONException { return parse(json,true,false); }
    public Catalog parseMixedDemo(String json) throws JSONException { return parse(json,false,true); }
    private Catalog parse(String json,boolean bundled,boolean mixed) throws JSONException {
        if (json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > MAX_BYTES) throw new JSONException("目录过大");
        JSONObject root = new JSONObject(json);
        integer(root,"schemaVersion",mixed?2:1,mixed?2:1);
        long revision = integer(root,"revision",1,Long.MAX_VALUE);
        JSONArray input = root.getJSONArray("channels");
        if ((!bundled && input.length() == 0) || input.length() > 2000) throw new JSONException("频道数须为 1..2000");
        Set<String> ids = new HashSet<>(), sourceIds = new HashSet<>(), urls = new HashSet<>();
        List<Channel> channels = new ArrayList<>();
        for (int i=0; i<input.length(); i++) {
            JSONObject item = input.getJSONObject(i);
            String id = identifier(item,"id");
            if (!ids.add(id)) throw new JSONException("频道 ID 重复");
            String name = text(item,"name",80), group = text(item,"group",16);
            if (!Arrays.asList("央视","卫视","地方","香港","国际").contains(group)) throw new JSONException("未知分类");
            String region = item.has("region") ? text(item,"region",80) : "";
            JSONArray lines = item.getJSONArray("sources");
            if (lines.length()>20) throw new JSONException("单频道线路过多");
            List<Channel.Source> sources = new ArrayList<>();
            for (int j=0; j<lines.length(); j++) {
                JSONObject line = lines.getJSONObject(j);
                String sid = identifier(line,"id");
                if (!sourceIds.add(sid)) throw new JSONException("线路重复");
                String type=mixed?text(line,"type",32):"http";
                int priority=(int)integer(line,"priority",0,100);
                if("yangshipin".equals(type)) {
                    for(java.util.Iterator<String> keys=line.keys();keys.hasNext();) {
                        if(!Arrays.asList("id","type","priority","cnlid","livepid").contains(keys.next())) throw new JSONException("接口来源含未知字段");
                    }
                    String cnlid=text(line,"cnlid",24),livepid=text(line,"livepid",24);
                    if(!cnlid.matches("[0-9]{1,24}") || !livepid.matches("[0-9]{1,24}")) throw new JSONException("官方频道标识格式无效");
                    Channel.Source source=Channel.Source.yangshipin(sid,cnlid,livepid,priority);
                    if(!urls.add(source.configurationIdentity()))throw new JSONException("接口来源重复");
                    sources.add(source);continue;
                }
                if(!"http".equals(type))throw new JSONException("未知来源类型");
                String url = text(line,"url",2048);
                if (!urls.add(url)) throw new JSONException("线路重复");
                try { SafeHttp.validate(url,false); } catch (IllegalArgumentException e) { throw new JSONException("线路地址无效"); }
                String mime = line.optString("mimeType", "");
                if (!Arrays.asList("","application/x-mpegURL","application/vnd.apple.mpegurl","application/dash+xml","video/mp2t","video/mp4").contains(mime)) throw new JSONException("不支持的媒体类型");
                String upstream = line.has("upstream") ? text(line,"upstream",120) : "";
                sources.add(new Channel.Source(sid,url,upstream,mime,priority));
            }
            channels.add(new Channel(id,name,group,region,sources));
        }
        return new Catalog(revision,channels);
    }
    private String identifier(JSONObject o,String key) throws JSONException {
        String id=text(o,key,100);
        if(!id.matches("[A-Za-z0-9._-]+")) throw new JSONException("ID 格式无效");
        return id;
    }
}
