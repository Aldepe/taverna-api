package io.github.aldepe.taverna.images.application;

import io.github.aldepe.taverna.images.domain.Image;
import io.github.aldepe.taverna.images.domain.ImageKind;
import io.github.aldepe.taverna.images.domain.Shelf;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import java.util.List;
import java.util.Optional;

public interface ImageRepositoryPort {

    Optional<Image> find(ImageId id);

    /** The last one that was uploaded goes first. */
    List<Image> in(CampaignId campaign, ImageKind kind);

    /** The one of the campaign that came out of this other one, if there is one already. */
    Optional<Image> copyIn(CampaignId campaign, ImageId original);

    int count(Shelf shelf);

    void add(Image image);

    /** Its pieces are there from now on. */
    void markAsCut(ImageId id);

    void delete(ImageId id);
}
