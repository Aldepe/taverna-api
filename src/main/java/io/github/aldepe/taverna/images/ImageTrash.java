package io.github.aldepe.taverna.images;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;

/** Keeps for some time what somebody deletes. Another module knows how. */
public interface ImageTrash {
    void keeping(CampaignId campaign, AccountId who, ImageId image, String name, Runnable deletion);
}
