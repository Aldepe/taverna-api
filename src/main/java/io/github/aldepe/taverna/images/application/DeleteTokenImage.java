package io.github.aldepe.taverna.images.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.images.ImageLibrary;
import io.github.aldepe.taverna.images.ImageTrash;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.UseCase;

/** The tokens that were using it stay, with the letter of their name instead. */
@UseCase
public class DeleteTokenImage {

    private final CampaignSeats seats;
    private final ImageLibrary library;
    private final ImageRepositoryPort images;
    private final ImageTrash trash;

    public DeleteTokenImage(CampaignSeats seats, ImageLibrary library, ImageRepositoryPort images, ImageTrash trash) {
        this.seats = seats;
        this.library = library;
        this.images = images;
        this.trash = trash;
    }

    public void execute(CampaignId campaign, AccountId who, ImageId image) {
        seats.asDm(campaign, who);
        library.checkToken(campaign, image);
        var name = images.find(image).orElseThrow().name();
        trash.keeping(campaign, who, image, name, () -> library.delete(image));
    }
}
