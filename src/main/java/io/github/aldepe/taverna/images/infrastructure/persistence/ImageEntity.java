package io.github.aldepe.taverna.images.infrastructure.persistence;

import io.github.aldepe.taverna.images.domain.Image;
import io.github.aldepe.taverna.images.domain.ImageFile;
import io.github.aldepe.taverna.images.domain.ImageFormat;
import io.github.aldepe.taverna.images.domain.ImageKind;
import io.github.aldepe.taverna.images.domain.Shelf.OfAccount;
import io.github.aldepe.taverna.images.domain.Shelf.OfCampaign;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Entity
@Table(name = "image")
class ImageEntity {

    @Id
    private UUID id;

    /** Either this one or the next. */
    @Column(name = "campaign_id", updatable = false)
    private UUID campaignId;

    @Column(name = "account_id", updatable = false)
    private UUID accountId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private ImageKind kind;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private ImageFormat format;

    @Column(nullable = false, updatable = false)
    private int width;

    @Column(nullable = false, updatable = false)
    private int height;

    @Column(nullable = false, updatable = false)
    private int bytes;

    @Column(name = "uploaded_at", nullable = false, updatable = false)
    private Instant uploadedAt;

    @Column(name = "copy_of", updatable = false)
    private UUID copyOf;

    @Column(nullable = false)
    private boolean cut;

    /** For Hibernate. */
    protected ImageEntity() {}

    ImageEntity(Image image) {
        this.id = image.id().value();
        this.campaignId = image.shelf().inCampaign().map(CampaignId::value).orElse(null);
        this.accountId = image.shelf().inAccount().map(AccountId::value).orElse(null);
        this.kind = image.kind();
        this.name = image.name();
        this.format = image.file().format();
        this.width = image.file().width();
        this.height = image.file().height();
        this.bytes = image.file().bytes();
        this.uploadedAt = image.uploadedAt();
        this.copyOf = image.copyOf().map(ImageId::value).orElse(null);
        this.cut = image.cut();
    }

    void markAsCut() {
        this.cut = true;
    }

    Image toImage() {
        var file = new ImageFile(format, width, height, bytes);
        var shelf = campaignId == null
                ? new OfAccount(new AccountId(accountId))
                : new OfCampaign(new CampaignId(campaignId));
        return new Image(
                new ImageId(id),
                shelf,
                kind,
                name,
                file,
                uploadedAt,
                Optional.ofNullable(copyOf).map(ImageId::new),
                cut);
    }
}
