package io.github.aldepe.taverna.story;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.PageId;
import java.util.Optional;

/** For the module that knows who is in each encounter. The story only knows that it is one of its pages. */
public interface Encounters {

    /** Somebody of the story who can fight: with which name, which face, and with the numbers of which monster. */
    record Person(String name, Optional<ImageId> face, Optional<EntryId> monster) {}

    /** Where it happens, if the DM has already chosen it. Refuses when there is no such encounter. */
    Optional<MapId> mapOf(CampaignId campaign, PageId encounter);

    /**
     * The same, and whatever changes in this campaign waits until this is over. Only for the DM, and it refuses anybody
     * else.
     */
    Optional<MapId> hold(CampaignId campaign, PageId encounter, AccountId dm);

    Person person(CampaignId campaign, PageId person);
}
