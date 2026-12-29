package io.github.aldepe.taverna.images.infrastructure.persistence;

import io.github.aldepe.taverna.images.domain.Image;
import io.github.aldepe.taverna.images.domain.ImageFile;
import io.github.aldepe.taverna.images.domain.ImageFormat;
import io.github.aldepe.taverna.images.domain.ImageKind;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "image")
class ImageEntity {

    @Id
    private UUID id;

    @Column(name = "campaign_id", nullable = false, updatable = false)
    private UUID campaignId;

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

    /** For Hibernate. */
    protected ImageEntity() {}

    ImageEntity(Image image) {
        this.id = image.id().value();
        this.campaignId = image.campaign().value();
        this.kind = image.kind();
        this.name = image.name();
        this.format = image.file().format();
        this.width = image.file().width();
        this.height = image.file().height();
        this.bytes = image.file().bytes();
        this.uploadedAt = image.uploadedAt();
    }

    Image toImage() {
        var file = new ImageFile(format, width, height, bytes);
        return new Image(new ImageId(id), new CampaignId(campaignId), kind, name, file, uploadedAt);
    }
}
