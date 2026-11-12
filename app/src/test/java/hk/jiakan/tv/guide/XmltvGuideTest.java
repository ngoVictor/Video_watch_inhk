package hk.jiakan.tv.guide;

import hk.jiakan.core.FutureFeatures.Programme;
import hk.jiakan.tv.net.SafeHttp;
import org.junit.Test;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.GZIPOutputStream;
import static org.junit.Assert.*;

public class XmltvGuideTest {
    private static final long DAY=1793635200000L; // 2026-11-03 00:00 +0800
    private static final String JSON="{\"schemaVersion\":1,\"revision\":1,\"channels\":[{\"id\":\"demo.one\",\"name\":\"示例\",\"group\":\"央视\",\"sources\":[]}],\"epg\":{\"schemaVersion\":1,\"format\":\"xmltv\",\"url\":\"https://example.org/epg.gz\",\"mappings\":{\"demo.one\":\"one\"}}}";
    private static final String PROGRAMME="<programme channel='one' start='20261102233000 +0800' stop='20261103003000 +0800'><title>Cross &amp; midnight</title></programme>";
    private static final String XML="<tv><channel id='one'><display-name>Example</display-name></channel>"+PROGRAMME+"</tv>";
    private byte[] bytes(String value){return value.getBytes(StandardCharsets.UTF_8);}
    private XmltvParser.Snapshot parse(String value)throws Exception{return XmltvParser.parse(bytes(value),Collections.singletonMap("demo.one","one"),new SafeHttp.Request());}
    private void rejected(String value)throws Exception{try{parse(value);fail("invalid XML accepted");}catch(IOException expected){assertNotNull(expected.getMessage());}}
    @Test public void configUsesExistingCatalogueAndExactMapping()throws Exception {
        XmltvConfiguration c=XmltvConfiguration.parse(JSON);assertEquals("one",c.mappings.get("demo.one"));assertTrue(c.channels.get(0).sources.isEmpty());
    }
    @Test public void configRejectsHttpUnknownVersionAndMissingMapping()throws Exception {
        for(String value:new String[]{JSON.replace("https:","http:"),JSON.replace("\"format\":\"xmltv\"","\"format\":\"json\""),JSON.replace("\"demo.one\":\"one\"","\"other\":\"one\"")}) {
            try{XmltvConfiguration.parse(value);fail("invalid config accepted");}catch(org.json.JSONException expected){assertNotNull(expected.getMessage());}
        }
    }
    private String manyChannels(int count)throws Exception {
        org.json.JSONObject json=new org.json.JSONObject(JSON);org.json.JSONArray channels=json.getJSONArray("channels");
        for(int i=1;i<count;i++)channels.put(new org.json.JSONObject().put("id","demo."+i).put("name","频道"+i).put("group","卫视").put("sources",new org.json.JSONArray()));
        return json.toString();
    }
    @Test public void largeCatalogueAllowsPartialGuideWithoutBorrowingOtherChannel()throws Exception {
        XmltvConfiguration config=XmltvConfiguration.parse(manyChannels(100));assertEquals(100,config.channels.size());assertEquals(1,config.mappings.size());
        int[] requests={0};XmltvProgramGuide guide=new XmltvProgramGuide(config,(url,r)->{requests[0]++;return bytes(XML);});
        assertFalse(guide.supports("demo.99"));
        assertTrue(guide.cached("demo.99",DAY,DAY+86400000).programmes.isEmpty());
        assertTrue(guide.load("demo.99",DAY,DAY+86400000,new SafeHttp.Request(),true).source.contains("暂无节目单映射"));
        assertEquals(0,requests[0]);guide.importSnapshot(bytes(XML),new SafeHttp.Request());
        assertEquals(1,guide.cached("demo.one",DAY,DAY+86400000).programmes.size());
        assertTrue(guide.cached("demo.99",DAY,DAY+86400000).programmes.isEmpty());
    }
    @Test public void fullDemoRejectsOverLimitUnknownKeysEmptyAndDuplicateMappings()throws Exception {
        String two=manyChannels(2);
        for(String value:new String[]{manyChannels(101),two.replace("\"demo.one\":\"one\"",""),two.replace("\"demo.one\":\"one\"","\"unknown\":\"one\""),two.replace("\"demo.one\":\"one\"","\"demo.one\":\"one\",\"demo.1\":\"one\"")}) {
            try{XmltvConfiguration.parse(value);fail("invalid full demo accepted");}catch(org.json.JSONException expected){assertNotNull(expected.getMessage());}
        }
    }
    @Test public void parsesCrossMidnightWithExplicitTimezoneAndNoReplay()throws Exception {
        List<Programme> rows=parse(XML).query("demo.one",DAY,DAY+86400000L);assertEquals(1,rows.size());
        assertEquals("Cross & midnight",rows.get(0).title);assertEquals(DAY-1800000,rows.get(0).startUtcMillis);
        assertTrue(rows.get(0).replayId.isEmpty());assertTrue(rows.get(0).officialReplayUrl.isEmpty());
    }
    @Test public void utcAndLocalTimesProduceSameInstant()throws Exception {
        String utc=XML.replace("20261102233000 +0800","20261102153000 +0000").replace("20261103003000 +0800","20261102163000 +0000");
        assertEquals(parse(XML).query("demo.one",DAY,DAY+86400000).get(0).startUtcMillis,parse(utc).query("demo.one",DAY,DAY+86400000).get(0).startUtcMillis);
    }
    @Test public void detectsGzipByBodyAndRemovesExactDuplicates()throws Exception {
        ByteArrayOutputStream out=new ByteArrayOutputStream();try(GZIPOutputStream gzip=new GZIPOutputStream(out)){gzip.write(bytes(XML.replace("</tv>",PROGRAMME+"</tv>")));}
        assertEquals(1,XmltvParser.parse(out.toByteArray(),Collections.singletonMap("demo.one","one"),new SafeHttp.Request()).query("demo.one",DAY,DAY+86400000).size());
    }
    @Test public void standardXmltvDoctypeDoesNotFetchExternalDtd()throws Exception {
        assertEquals(1,parse("<!DOCTYPE tv SYSTEM 'https://example.invalid/xmltv.dtd'>"+XML).query("demo.one",DAY,DAY+86400000).size());
    }
    @Test public void rejectsInvalidRootTruncatedXmlAndMissingChannel()throws Exception {
        rejected(XML.replace("<tv>","<other>").replace("</tv>","</other>"));rejected(XML.substring(0,XML.length()-5));rejected(XML.replace("channel id='one'","channel id='other'"));
    }
    @Test public void rejectsDtdMissingTimezoneInvalidDateAndReverseInterval()throws Exception {
        rejected("<!DOCTYPE tv [<!ENTITY x 'test'>]>"+XML);
        rejected(XML.replace("20261102233000 +0800","20261102233000"));
        rejected(XML.replace("20261102233000","20260230233000"));
        rejected(XML.replace("20261103003000","20261101233000"));
    }
    @Test public void cancelledParseCannotCommitSnapshot()throws Exception {
        SafeHttp.Request request=new SafeHttp.Request();request.cancel();
        try{XmltvParser.parse(bytes(XML),Collections.singletonMap("demo.one","one"),request);fail();}catch(InterruptedIOException expected){assertTrue(request.isCancelled());}
    }
    @Test public void failedRefreshRetainsImportedSnapshotAndMarksStale()throws Exception {
        XmltvProgramGuide guide=new XmltvProgramGuide(XmltvConfiguration.parse(JSON),(url,r)->{throw new IOException("offline");});
        guide.importSnapshot(bytes(XML),new SafeHttp.Request());
        GuideService.Result result=guide.load("demo.one",DAY,DAY+86400000,new SafeHttp.Request(),true);
        assertTrue(result.stale);assertEquals(1,result.programmes.size());assertTrue(result.source.contains("导入快照"));
    }
    @Test public void malformedOrEmptyRefreshCannotEraseCache()throws Exception {
        for(String replacement:new String[]{"<broken>",XML.replace("20261102233000","20261104233000").replace("20261103003000","20261105003000")}) {
            XmltvProgramGuide guide=new XmltvProgramGuide(XmltvConfiguration.parse(JSON),(url,r)->bytes(replacement));guide.importSnapshot(bytes(XML),new SafeHttp.Request());
            assertTrue(guide.load("demo.one",DAY,DAY+86400000,new SafeHttp.Request(),true).stale);
            assertEquals(1,guide.cached("demo.one",DAY,DAY+86400000).programmes.size());
        }
    }
    @Test public void cacheIsSharedWithoutAdditionalDownloads()throws Exception {
        int[] downloads={0};XmltvProgramGuide guide=new XmltvProgramGuide(XmltvConfiguration.parse(JSON),(url,r)->{downloads[0]++;return bytes(XML);});
        guide.load("demo.one",DAY,DAY+86400000,new SafeHttp.Request(),true);
        guide.load("demo.one",DAY,DAY+86400000,new SafeHttp.Request(),false);assertEquals(1,downloads[0]);
        XmltvProgramGuide other=new XmltvProgramGuide(XmltvConfiguration.parse(JSON));assertFalse(other.hasCache());
    }
}
