package hk.jiakan.tv.playback;
import org.junit.Test;
import static org.junit.Assert.*;
public final class SourceFailuresTest {
    @Test public void unsupportedAbiIsNotReportedAsNetworkTimeout(){
        assertTrue(SourceFailures.display("native_unavailable").contains("系统不支持"));
        assertFalse(SourceFailures.display("native_unavailable").contains("超时"));
        assertTrue(SourceFailures.display("provider_timeout").contains("取流超时"));
        assertTrue(SourceFailures.display("native_start_failed").contains("启动失败"));
    }
    @Test public void unknownNativeMessagesCannotExposeSecrets(){
        assertEquals("直播源连接失败",SourceFailures.display("https://example.org/?token=private"));
    }
}
