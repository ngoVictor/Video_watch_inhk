package hk.jiakan.tv.playback;

import hk.jiakan.core.Channel;

/** Called on the playback thread; completion is posted on that same thread. */
public interface SourcePreparation {
    interface Callback { void ready(String uri); void failed(String reason); }
    void open(Channel.Source source,Callback callback);
    void close();
    static SourcePreparation direct() {
        return new SourcePreparation() {
            @Override public void open(Channel.Source source,Callback callback) {
                if("http".equals(source.type)) callback.ready(source.url);
                else callback.failed("当前构建不支持此来源");
            }
            @Override public void close() {}
        };
    }
}
