package io.github.aldepe.taverna.images.application;

import io.github.aldepe.taverna.images.application.ImageFilesPort.Version;
import io.github.aldepe.taverna.images.domain.Image;
import io.github.aldepe.taverna.images.domain.ImageKind;
import io.github.aldepe.taverna.images.domain.ImageProblem;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.Mesh;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import java.io.IOException;
import java.io.UncheckedIOException;

/**
 * An image that has not come through the usual door, because it was in a file with a whole campaign. It has to be as
 * checked as the ones that somebody uploads.
 */
@UseCase
public class CheckImage {

    private final ImageRepositoryPort images;
    private final ImageFilesPort files;

    public CheckImage(ImageRepositoryPort images, ImageFilesPort files) {
        this.images = images;
        this.files = files;
    }

    public void execute(ImageId id) {
        var image = images.find(id).orElseThrow(CheckImage::notAnImage);
        if (!Image.checked(image.kind(), read(image, Version.WHOLE)).equals(image.file())) {
            throw notAnImage();
        }
        if (image.kind().hasSmallOne()
                && Image.checked(ImageKind.TOKEN, read(image, Version.SMALL)).format()
                        != image.file().format()) {
            throw notAnImage();
        }
        if (image.cut()) {
            var mesh = Mesh.over(image.file().width(), image.file().height());
            for (var row = 0; row < mesh.pieceRows(); row++) {
                for (var column = 0; column < mesh.pieceColumns(); column++) {
                    CutImages.check(mesh, column, row, files.readPiece(image, column, row));
                }
            }
        }
    }

    private byte[] read(Image image, Version version) {
        try (var content = files.open(image, version)) {
            return content.readAllBytes();
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    private static RefusedException notAnImage() {
        return new RefusedException(ImageProblem.NOT_AN_IMAGE);
    }
}
