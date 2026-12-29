package io.github.aldepe.taverna.images.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.images.domain.Image;
import io.github.aldepe.taverna.images.domain.ImageKind;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.List;

/** Only for the DM, because the names already say which monsters are waiting. */
@UseCase
public class ListTokenImages {

    private final CampaignSeats seats;
    private final ImageRepositoryPort images;

    public ListTokenImages(CampaignSeats seats, ImageRepositoryPort images) {
        this.seats = seats;
        this.images = images;
    }

    public List<Image> execute(CampaignId campaign, AccountId who) {
        seats.asDm(campaign, who);
        return images.in(campaign, ImageKind.TOKEN);
    }
}
