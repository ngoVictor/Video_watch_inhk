package hk.jiakan.tv.playback;

import hk.jiakan.core.Channel;
import java.util.Collections;
import org.junit.Test;
import static org.junit.Assert.*;

public final class UserSourcePreferencesTest {
    private Channel channel(Channel.Source s){return new Channel("one","one","央视","",Collections.singletonList(s));}
    @Test public void explicitPreferenceHasNoExpiryAndNeverStoresAPlayableUrl(){
        Channel.Source source=new Channel.Source("a","https://example.org/live?token=private","","",80);
        String raw=UserSourcePreferences.encode(source);
        assertFalse(raw.contains("private"));assertFalse(raw.contains("https"));assertFalse(raw.contains("savedAt"));
        assertSame(source,UserSourcePreferences.match(channel(source),raw));
    }
    @Test public void removedChangedAndMalformedPreferencesCannotSupplyPlaybackAddresses(){
        Channel.Source source=Channel.Source.yangshipin("api","123","456",80);
        String raw=UserSourcePreferences.encode(source);
        assertSame(source,UserSourcePreferences.match(channel(source),raw));
        assertNull(UserSourcePreferences.match(channel(Channel.Source.yangshipin("api","123","999",80)),raw));
        assertNull(UserSourcePreferences.match(new Channel("one","one","央视","",Collections.emptyList()),raw));
        assertNull(UserSourcePreferences.match(channel(source),"{broken}"));
    }
}
