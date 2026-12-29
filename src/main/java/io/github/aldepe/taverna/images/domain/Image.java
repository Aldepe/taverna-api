package io.github.aldepe.taverna.images.domain;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Texts;
import java.time.Instant;
import java.util.Objects;

/** An image of a campaign. It never changes: another image is another one, with another identifier. */
public record Image(ImageId id, CampaignId campaign, ImageKind kind, String name, ImageFile file, Instant uploadedAt) {

    public static final int MAX_NAME_LENGTH = 80;

    public Image {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(campaign, "campaign");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(uploadedAt, "uploadedAt");
        name = Texts.name(name, MAX_NAME_LENGTH, ImageProblem.IMAGE_NAME_NOT_VALID);
    }

    public static Image uploadedAt(Instant now, CampaignId campaign, ImageKind kind, String name, byte[] content) {
        return new Image(ImageId.random(), campaign, kind, name, checked(kind, content), now);
    }

    /** What a file really is, if it is an image and fits in what it is for. */
    public static ImageFile checked(ImageKind kind, byte[] content) {
        var file = ImageFile.read(content);
        if (!kind.accepts(file)) {
            throw new RefusedException(ImageProblem.IMAGE_TOO_BIG);
        }
        return file;
    }
}
