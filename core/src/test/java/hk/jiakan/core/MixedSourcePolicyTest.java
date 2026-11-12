package hk.jiakan.core;

import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;

public final class MixedSourcePolicyTest {
    private Channel channel(String id,String providerPid) {
        return new Channel(id,id,"央视","",Arrays.asList(
                new Channel.Source(id+"-url","https://example.org/"+id,"direct","",100),
                Channel.Source.yangshipin(id+"-ysp","123",providerPid,80)));
    }
    @Test public void eachChannelRemembersItsOwnStableProviderAndCanFallBackToDirect() {
        FailoverPolicy policy=new FailoverPolicy();Channel a=channel("a","456"),b=channel("b","789");
        assertEquals("a-url",policy.tune(a,0,true).source.id);
        assertEquals("a-ysp",policy.error(1000,true).source.id);
        policy.prepared(20000);
        for(int i=1;i<=31;i++)policy.sample(20000+i*1000,true,true,false,i);
        assertEquals("a-ysp",policy.preferred().id);
        assertEquals("b-url",policy.tune(b,52000,true).source.id);
        assertEquals("a-ysp",policy.tune(channel("a","456"),180000,true).source.id);
        assertEquals("a-url",policy.error(181000,true).source.id);
    }
    @Test public void changedOfficialIdentityCannotInheritPreviousPreference() {
        FailoverPolicy policy=new FailoverPolicy();Channel old=channel("a","456");
        policy.restorePreferred(old,old.sources.get(1),1000);
        assertEquals("a-ysp",policy.tune(old,2000,true).source.id);
        assertEquals("a-url",policy.tune(channel("a","999"),3000,true).source.id);
        assertNull(policy.preferred());
    }
    @Test public void preparationGetsASeparatePlaybackStartupWindow() {
        FailoverPolicy policy=new FailoverPolicy();policy.tune(channel("a","456"),0,true);
        policy.prepared(25000);
        assertEquals(FailoverPolicy.Kind.NONE,policy.sample(26000,true,true,true,0).kind);
        assertEquals("a-ysp",policy.sample(37000,true,true,true,0).source.id);
    }
}
