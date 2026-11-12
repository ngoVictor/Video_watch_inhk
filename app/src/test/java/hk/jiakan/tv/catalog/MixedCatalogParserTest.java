package hk.jiakan.tv.catalog;

import hk.jiakan.core.Channel;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class MixedCatalogParserTest {
    private String document(String sources) {return "{\"schemaVersion\":2,\"revision\":1,\"channels\":[{\"id\":\"sample\",\"name\":\"示例\",\"group\":\"央视\",\"sources\":["+sources+"]}]}";}
    private String provider() {return "{\"id\":\"api\",\"type\":\"yangshipin\",\"cnlid\":\"123\",\"livepid\":\"456\",\"priority\":80}";}
    @Test public void preservesMixedSourcesAndLogicalIdentity()throws Exception {
        Catalog c=new CatalogParser().parseMixedDemo(document("{\"id\":\"url\",\"type\":\"http\",\"url\":\"https://example.org/live.m3u8\",\"priority\":100},"+provider()));
        assertEquals(2,c.channels.get(0).sources.size());Channel.Source source=c.channels.get(0).sources.get(1);
        assertEquals("yangshipin",source.type);assertEquals("",source.url);assertEquals("123",source.cnlid);
        assertEquals(source.configurationIdentity(),Channel.Source.yangshipin("different-id","123","456",10).configurationIdentity());
    }
    @Test public void rejectsV1UnknownTypesInvalidIdsDuplicateProvidersAndRuntimeCredentials()throws Exception {
        String original=document(provider());
        String[] invalid={original.replace("schemaVersion\":2","schemaVersion\":1"),original.replace("yangshipin","unknown"),
                original.replace("\"123\"","\"not-an-id\""),original.replace("\"priority\":80","\"priority\":80,\"token\":\"secret\""),
                document(provider()+","+provider().replace("\"api\"","\"other\""))};
        for(String value:invalid){try{new CatalogParser().parseMixedDemo(value);fail("accepted invalid descriptor");}catch(JSONException expected){assertNotNull(expected.getMessage());}}
    }
}
