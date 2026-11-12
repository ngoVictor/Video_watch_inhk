package hk.jiakan.tv.catalog;

import hk.jiakan.core.Channel;
import hk.jiakan.tv.guide.XmltvConfiguration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class Catalog {
    public final long revision;
    public final List<Channel> channels;
    public final XmltvConfiguration xmltv;
    public Catalog(long revision, List<Channel> channels) {
        this(revision,channels,null);
    }
    public Catalog(long revision,List<Channel> channels,XmltvConfiguration xmltv) {
        this.revision = revision; this.channels = Collections.unmodifiableList(new ArrayList<>(channels));
        this.xmltv=xmltv;
    }
}
