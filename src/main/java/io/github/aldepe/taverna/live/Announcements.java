package io.github.aldepe.taverna.live;

import io.github.aldepe.taverna.shared.CampaignId;
import java.time.Instant;
import java.util.List;

/** What has to be told to everybody who has some campaign open, whichever it is. */
public interface Announcements {

    /**
     * Taverna is going to close. What they have done is already saved, but they should know why it stops answering.
     *
     * @param comesBack whether it is only for a moment, because of an update
     */
    void closing(Instant at, boolean comesBack);

    /** Something has come back, or everything is another thing: what is on the screens may be old. */
    void lookAgain(CampaignId campaign);

    /** The names of whoever would lose something, once each. */
    List<String> whoIsInside();
}
