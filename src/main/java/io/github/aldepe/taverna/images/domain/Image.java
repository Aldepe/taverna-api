package io.github.aldepe.taverna.images.domain;

import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Texts;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * An image of a campaign or of somebody. It never changes: another image is another one, with another identifier. The
 * one of a campaign can be a copy of the one that somebody has. If it has been cut, its pieces are also there.
 */
public record Image(
        ImageId id,
        Shelf shelf,
        ImageKind kind,
        String name,
        ImageFile file,
        Instant uploadedAt,
        Optional<ImageId> copyOf,
        boolean cut) {

    public static final int MAX_NAME_LENGTH = 80;

    public Image {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(shelf, "shelf");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(uploadedAt, "uploadedAt");
        Objects.requireNonNull(copyOf, "copyOf");
        name = Texts.name(name, MAX_NAME_LENGTH, ImageProblem.IMAGE_NAME_NOT_VALID);
    }

    public static Image uploadedAt(Instant now, Shelf shelf, ImageKind kind, String name, byte[] content) {
        return new Image(ImageId.random(), shelf, kind, name, checked(kind, content), now, Optional.empty(), false);
    }

    public Image copiedTo(Shelf other, Instant now) {
        return new Image(ImageId.random(), other, kind, name, file, now, Optional.of(id), false);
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
