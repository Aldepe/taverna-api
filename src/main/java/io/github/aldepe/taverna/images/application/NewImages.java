package io.github.aldepe.taverna.images.application;

import io.github.aldepe.taverna.images.application.ImageFilesPort.Version;
import io.github.aldepe.taverna.images.domain.Image;
import io.github.aldepe.taverna.images.domain.ImageKind;
import io.github.aldepe.taverna.images.domain.ImageProblem;
import io.github.aldepe.taverna.images.domain.Shelf;
import io.github.aldepe.taverna.shared.RefusedException;
import java.time.Clock;

/** Checks an image and keeps its file and its row, whatever it is for. */
final class NewImages {

    /** Enough for years of playing, and a limit for whoever wants to fill the disk. */
    static final int MAX_IMAGES = 1000;

    private final ImageRepositoryPort images;
    private final ImageFilesPort files;
    private final Clock clock;

    NewImages(ImageRepositoryPort images, ImageFilesPort files, Clock clock) {
        this.images = images;
        this.files = files;
        this.clock = clock;
    }

    Image keep(Shelf shelf, ImageKind kind, String name, byte[] content) {
        return add(Image.uploadedAt(clock.instant(), shelf, kind, name, content), content);
    }

    Image copy(Image original, Shelf shelf, byte[] content) {
        return add(original.copiedTo(shelf, clock.instant()), content);
    }

    private Image add(Image image, byte[] content) {
        if (images.count(image.shelf()) >= MAX_IMAGES) {
            throw new RefusedException(ImageProblem.TOO_MANY_IMAGES);
        }
        images.add(image);
        files.save(image, Version.WHOLE, content);
        return image;
    }
}
