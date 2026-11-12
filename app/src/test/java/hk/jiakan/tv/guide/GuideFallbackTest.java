package hk.jiakan.tv.guide;

import hk.jiakan.core.Channel;
import hk.jiakan.core.FutureFeatures.Programme;
import hk.jiakan.tv.net.SafeHttp;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class GuideFallbackTest {
    private GuideService provider(boolean fail,boolean replay){return new GuideService(){
        @Override public boolean supports(String id){return true;}
        @Override public Result load(String id,long from,long until,SafeHttp.Request request,boolean refresh)throws Exception{
            if(fail)throw new java.io.IOException("fixture");return new Result(Collections.singletonList(new Programme(id,"节目",from,until)),false,"fixture");
        }
        @Override public List<Channel.Source> resolve(Programme p,SafeHttp.Request request){return replay?Collections.singletonList(new Channel.Source("replay","https://example.org/replay","","",80)):Collections.emptyList();}
    };}
    @Test public void xmltvFailureCanUseExistingGuideAndReplayRemainsIndependent()throws Exception{
        ProgrammeGuide guide=new ProgrammeGuide(provider(true,false),provider(false,true));
        assertEquals(1,guide.load("sample",0,60000,new SafeHttp.Request(),false).programmes.size());
        assertEquals("replay",guide.resolve(new Programme("sample","节目",0,60000),new SafeHttp.Request()).get(0).id);
    }
}
