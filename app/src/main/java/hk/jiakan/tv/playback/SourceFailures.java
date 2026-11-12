package hk.jiakan.tv.playback;

/** Short user-facing causes; never expose native exceptions or signed URLs. */
public final class SourceFailures {
    private SourceFailures(){}
    public static String display(String code){
        switch(code){
            case "native_unavailable":return "当前系统不支持央视频模块";
            case "native_start_failed":return "央视频模块启动失败";
            case "prepare_timeout":return "直播准备超时";
            case "region_restricted":return "上游限制当前地区播放";
            case "provider_timeout":return "央视频取流超时";
            default:return "直播源连接失败";
        }
    }
}
