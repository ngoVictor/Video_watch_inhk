package hk.jiakan.tv.guide;

import android.content.Context;
import hk.jiakan.core.Channel;
import hk.jiakan.core.FutureFeatures.Programme;
import hk.jiakan.tv.net.SafeHttp;
import java.util.*;

/** Explicit provider routing; neither the UI nor core knows endpoint or replay ID formats. */
public final class ProgrammeGuide implements GuideService {
    private final List<GuideService> providers;
    public ProgrammeGuide(Context context) { this(new CctvProgramGuide(context),new TvbProgramGuide(context)); }
    public ProgrammeGuide(GuideService... providers) { this.providers=Arrays.asList(providers); }
    private GuideService provider(String id) { for(GuideService p:providers) if(p.supports(id)) return p;return null; }
    @Override public boolean supports(String id) { return provider(id)!=null; }
    @Override public Result load(String id,long from,long until,SafeHttp.Request request,boolean refresh) throws Exception {
        request.check();Exception failure=null;Result empty=null;
        for(GuideService p:providers)if(p.supports(id)){
            try{Result result=p.load(id,from,until,request,refresh);if(!result.programmes.isEmpty())return result;empty=result;}
            catch(Exception error){request.check();failure=error;}
        }
        if(empty!=null)return empty;if(failure!=null)throw failure;
        return new Result(Collections.emptyList(),false,"");
    }
    @Override public List<Channel.Source> resolve(Programme programme,SafeHttp.Request request) throws Exception {
        request.check();for(GuideService p:providers)if(p.supports(programme.channelId)){
            List<Channel.Source> result=p.resolve(programme,request);if(!result.isEmpty())return result;
        }return Collections.emptyList();
    }
    @Override public String officialReplayPage(Programme programme) {
        for(GuideService p:providers)if(p.supports(programme.channelId)){String url=p.officialReplayPage(programme);if(!url.isEmpty())return url;}return "";
    }
}
