package io.github.aldepe.taverna.story;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.Viewer;
import java.util.Collection;

/** For the module that puts the places of the story on a map. */
public interface Places {

    /** Who has been told about each one of some places. The DM knows all of them. */
    @FunctionalInterface
    interface Known {
        boolean to(Viewer viewer, PageId place);
    }

    /** Refuses when the story of this campaign has no such place. */
    void check(CampaignId campaign, PageId place);

    Known known(CampaignId campaign, Collection<PageId> places);
}
