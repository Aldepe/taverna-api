package io.github.aldepe.taverna.dice;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.PageId;
import java.util.Optional;

/** For the module that knows whether a campaign is being played now, and in which session. */
public interface Evening {

    Optional<PageId> of(CampaignId campaign);
}
