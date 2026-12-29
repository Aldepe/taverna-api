package io.github.aldepe.taverna.live.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.live.Listener;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.Optional;

/** From here on, this device hears what happens in the campaign. */
@UseCase
public class EnterCampaign {

    private final CampaignSeats seats;
    private final Presence presence;

    public EnterCampaign(CampaignSeats seats, Presence presence) {
        this.seats = seats;
        this.presence = presence;
    }

    /** Gives back the campaign that it has left to come here, if there was one. */
    public Optional<CampaignId> execute(CampaignId campaign, AccountId who, String device) {
        var seat = seats.asMember(campaign, who);
        return presence.enter(campaign, new Listener(device, who, seat.dm()));
    }
}
