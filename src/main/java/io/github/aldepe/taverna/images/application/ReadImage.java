package io.github.aldepe.taverna.images.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.images.ImageAudience;
import io.github.aldepe.taverna.images.domain.Image;
import io.github.aldepe.taverna.images.domain.ImageProblem;
import io.github.aldepe.taverna.images.domain.Shelf.OfAccount;
import io.github.aldepe.taverna.images.domain.Shelf.OfCampaign;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.List;
import java.util.Optional;

/** An image, for whoever can see it at this moment. */
@UseCase
public class ReadImage {

    private final ImageRepositoryPort images;
    private final CampaignSeats seats;
    private final List<ImageAudience> audiences;

    public ReadImage(ImageRepositoryPort images, CampaignSeats seats, List<ImageAudience> audiences) {
        this.images = images;
        this.seats = seats;
        this.audiences = List.copyOf(audiences);
    }

    /** To whoever cannot see it, it says the same as if there was none. */
    public Image execute(ImageId id, AccountId who) {
        return images.find(id).filter(image -> canSee(image, who)).orElseThrow(ReadImage::notFound);
    }

    /** The images of the tokens do not have one, because they are already small. */
    public Image small(ImageId id, AccountId who) {
        return Optional.of(execute(id, who))
                .filter(image -> image.kind().hasSmallOne())
                .orElseThrow(ReadImage::notFound);
    }

    private boolean canSee(Image image, AccountId who) {
        return switch (image.shelf()) {
            case OfAccount(var account) -> account.equals(who);
            case OfCampaign(var campaign) ->
                seats.in(campaign).stream()
                        .filter(seat -> seat.account().equals(who))
                        .anyMatch(seat ->
                                seat.dm() || audiences.stream().anyMatch(audience -> audience.shows(image.id(), who)));
        };
    }

    private static RefusedException notFound() {
        return new RefusedException(ImageProblem.IMAGE_NOT_FOUND);
    }
}
