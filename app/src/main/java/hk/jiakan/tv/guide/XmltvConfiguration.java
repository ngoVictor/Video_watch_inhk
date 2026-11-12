package hk.jiakan.tv.guide;

import hk.jiakan.core.Channel;
import hk.jiakan.tv.catalog.Catalog;
import hk.jiakan.tv.catalog.CatalogParser;
import hk.jiakan.tv.net.SafeHttp;
import org.json.*;
import java.util.*;
import static hk.jiakan.tv.data.JsonFields.integer;

/** Experimental optional metadata; the normal catalogue consumer remains unchanged. */
public final class XmltvConfiguration {
    public static final int MAX_CHANNELS=100;
    public final String url;
    public final List<Channel> channels;
    public final Map<String,String> mappings;
    private XmltvConfiguration(String url,List<Channel> channels,Map<String,String> mappings) {
        this.url=url;this.channels=Collections.unmodifiableList(new ArrayList<>(channels));
        this.mappings=Collections.unmodifiableMap(mappings);
    }
    public static XmltvConfiguration parse(String json) throws JSONException {
        return parse(json,false);
    }
    public static XmltvConfiguration parse(String json,boolean mixed) throws JSONException {
        Catalog catalog=mixed?new CatalogParser().parseMixedDemo(json):new CatalogParser().parse(json);
        if(catalog.channels.size()>MAX_CHANNELS) throw new JSONException("Demo 最多100个频道");
        JSONObject epg=new JSONObject(json).getJSONObject("epg");
        integer(epg,"schemaVersion",1,1);
        if(!"xmltv".equals(epg.getString("format"))) throw new JSONException("仅支持 XMLTV");
        String url=epg.getString("url");
        if(url.length()>2048) throw new JSONException("节目单地址过长");
        try {SafeHttp.validate(url,true);} catch(IllegalArgumentException e){throw new JSONException("节目单需要 HTTPS 地址");}
        JSONObject input=epg.getJSONObject("mappings");
        if(input.length()==0) throw new JSONException("至少需要一个节目单映射");
        Set<String> channelIds=new HashSet<>();for(Channel c:catalog.channels)channelIds.add(c.id);
        for(Iterator<String> keys=input.keys();keys.hasNext();)if(!channelIds.contains(keys.next()))
            throw new JSONException("节目单映射包含未知频道");
        Map<String,String> mappings=new LinkedHashMap<>();Set<String> upstream=new HashSet<>();
        for(Channel c:catalog.channels) {
            if(!input.has(c.id))continue;
            Object value=input.get(c.id);
            if(!(value instanceof String)) throw new JSONException("映射 ID 须为文字");
            String id=(String)value;
            if(id.trim().isEmpty() || id.length()>200 || id.matches("(?s).*\\p{Cntrl}.*") || !upstream.add(id))
                throw new JSONException("映射为空、重复或格式无效");
            mappings.put(c.id,id);
        }
        return new XmltvConfiguration(url,catalog.channels,mappings);
    }
}
