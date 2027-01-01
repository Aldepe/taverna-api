package io.github.aldepe.taverna.archive;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import java.nio.file.Path;
import java.sql.Connection;

/** Brings a campaign from another database with the same tables, or with the ones of before, such as the one of a copy. */
public interface OldCampaigns {

    record Brought(CampaignId campaign, String name, AccountId dm) {}

    /**
     * It is a new one, and the one that there is now stays as it is. It is for whoever was its DM, and the players who
     * still have an account are in it.
     *
     * @param images the folder with the images of all the campaigns
     * @param keeper who gets it when its DM does not have an account any more
     */
    Brought bring(Connection database, Path images, CampaignId campaign, AccountId keeper);
}
