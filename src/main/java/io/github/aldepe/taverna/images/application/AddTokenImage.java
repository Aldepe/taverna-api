package io.github.aldepe.taverna.images.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.images.domain.Image;
import io.github.aldepe.taverna.images.domain.ImageKind;
import io.github.aldepe.taverna.images.domain.Shelf.OfCampaign;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import java.time.Clock;

/** Keeps an image that the tokens of the campaign can use as many times as needed. */
@UseCase
public class AddTokenImage {

    private final CampaignSeats seats;
    private final NewImages newImages;

    public AddTokenImage(CampaignSeats seats, ImageRepositoryPort images, ImageFilesPort files, Clock clock) {
        this.seats = seats;
        this.newImages = new NewImages(images, files, clock);
    }

    public Image execute(CampaignId campaign, AccountId who, String name, byte[] content) {
        seats.asDm(campaign, who);
        return newImages.keep(new OfCampaign(campaign), ImageKind.TOKEN, name, content);
    }
}
