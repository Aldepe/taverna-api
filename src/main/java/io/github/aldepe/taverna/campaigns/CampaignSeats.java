package io.github.aldepe.taverna.campaigns;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import java.util.List;

/** Who is in each campaign, for the modules that keep something inside one. Their use cases begin by asking here. */
public interface CampaignSeats {

    /** For whoever is not in a campaign, it does not exist, and that is what the refusal says. */
    Seat asMember(CampaignId campaign, AccountId account);

    Seat asDm(CampaignId campaign, AccountId account);

    /** The DM first, and the players in the order they arrived. */
    List<Seat> in(CampaignId campaign);
}
