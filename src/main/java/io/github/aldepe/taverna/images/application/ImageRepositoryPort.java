package io.github.aldepe.taverna.images.application;

import io.github.aldepe.taverna.images.domain.Image;
import io.github.aldepe.taverna.images.domain.ImageKind;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import java.util.List;
import java.util.Optional;

public interface ImageRepositoryPort {

    Optional<Image> find(ImageId id);

    /** The last one that was uploaded goes first. */
    List<Image> in(CampaignId campaign, ImageKind kind);

    int count(CampaignId campaign);

    void add(Image image);

    void delete(ImageId id);
}
