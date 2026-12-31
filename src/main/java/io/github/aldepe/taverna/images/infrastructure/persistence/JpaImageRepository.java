package io.github.aldepe.taverna.images.infrastructure.persistence;

import io.github.aldepe.taverna.images.application.ImageRepositoryPort;
import io.github.aldepe.taverna.images.domain.Image;
import io.github.aldepe.taverna.images.domain.ImageKind;
import io.github.aldepe.taverna.images.domain.Shelf;
import io.github.aldepe.taverna.images.domain.Shelf.OfAccount;
import io.github.aldepe.taverna.images.domain.Shelf.OfCampaign;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
class JpaImageRepository implements ImageRepositoryPort {

    private final ImageJpaRepository images;
    private final EntityManager entities;

    JpaImageRepository(ImageJpaRepository images, EntityManager entities) {
        this.images = images;
        this.entities = entities;
    }

    @Override
    public Optional<Image> find(ImageId id) {
        return images.findById(id.value()).map(ImageEntity::toImage);
    }

    @Override
    public List<Image> in(CampaignId campaign, ImageKind kind) {
        return images.findByCampaignIdAndKindOrderByUploadedAtDesc(campaign.value(), kind).stream()
                .map(ImageEntity::toImage)
                .toList();
    }

    @Override
    public Optional<Image> copyIn(CampaignId campaign, ImageId original) {
        return images.findFirstByCampaignIdAndCopyOf(campaign.value(), original.value())
                .map(ImageEntity::toImage);
    }

    @Override
    public int count(Shelf shelf) {
        return switch (shelf) {
            case OfCampaign(var campaign) -> images.countByCampaignId(campaign.value());
            case OfAccount(var account) -> images.countByAccountId(account.value());
        };
    }

    @Override
    public void add(Image image) {
        entities.persist(new ImageEntity(image));
        // The map or the token that is about to use it needs the row to be there.
        entities.flush();
    }

    @Override
    public void markAsCut(ImageId id) {
        images.findById(id.value()).orElseThrow().markAsCut();
    }

    @Override
    public void delete(ImageId id) {
        images.deleteDirectly(id.value());
    }
}
