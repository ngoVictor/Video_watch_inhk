package hk.jiakan.core;

import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;

public final class UserSourcePolicyTest {
    private Channel channel(String id){return new Channel(id,id,"央视","",Arrays.asList(
            new Channel.Source(id+"-http","https://example.org/"+id,"http","",100),
            Channel.Source.yangshipin(id+"-api","123","456",60)));}
    @Test public void userFavoriteOutranksAutomaticStableHintButFailureStillFallsBack(){
        FailoverPolicy p=new FailoverPolicy();Channel c=channel("one");
        p.restorePreferred(c,c.sources.get(0),0);
        assertSame(c.sources.get(1),p.tune(c,1000,true,c.sources.get(1),null).source);
        assertSame(c.sources.get(0),p.error(2000,true).source);
        // A favorite is an input, not the automatically revoked stability hint.
        assertSame(c.sources.get(0),p.tune(c,3000,true,c.sources.get(1),null).source);
        assertSame(c.sources.get(1),p.tune(c,18000,true,c.sources.get(1),null).source);
    }
    @Test public void manualChoiceIsImmediateWithoutChangingTheNextTuneFavorite(){
        FailoverPolicy p=new FailoverPolicy();Channel c=channel("one");
        assertSame(c.sources.get(0),p.tune(c,0,true,c.sources.get(1),c.sources.get(0)).source);
        assertSame(c.sources.get(1),p.tune(c,1000,true,c.sources.get(1),null).source);
        assertSame(c.sources.get(0),p.error(2000,true).source);
        // Explicit manual selection may retry one cooling source.
        assertSame(c.sources.get(1),p.tune(c,3000,true,c.sources.get(1),c.sources.get(1)).source);
    }
    @Test public void foreignOrChangedDescriptorsCannotOverrideCurrentSources(){
        FailoverPolicy p=new FailoverPolicy();Channel c=channel("one"),other=channel("two");
        assertSame(c.sources.get(0),p.tune(c,0,true,other.sources.get(1),other.sources.get(1)).source);
        Channel.Source changed=Channel.Source.yangshipin(c.sources.get(1).id,"123","999",60);
        assertSame(c.sources.get(0),p.tune(c,1000,true,changed,changed).source);
        assertSame(other.sources.get(0),p.tune(other,2000,true,c.sources.get(1),null).source);
    }
    @Test public void manualChoiceWaitsForNetworkAndThenUsesRequestedSource(){
        FailoverPolicy p=new FailoverPolicy();Channel c=channel("one");
        assertEquals(FailoverPolicy.Kind.WAIT_NETWORK,p.tune(c,0,false,null,c.sources.get(1)).kind);
        assertSame(c.sources.get(1),p.sample(1000,true,true,true,0).source);
    }
    @Test public void cooldownExpiryDoesNotInterruptAHealthyFallback(){
        FailoverPolicy p=new FailoverPolicy();Channel c=channel("one");
        p.tune(c,0,true,c.sources.get(1),null);p.error(1000,true);
        for(int i=1;i<=40;i++)assertEquals(FailoverPolicy.Kind.NONE,p.sample(1000+i*1000,true,true,false,i).kind);
        assertSame(c.sources.get(0),p.current());
        assertSame(c.sources.get(1),p.tune(c,42000,true,c.sources.get(1),null).source);
    }
}
