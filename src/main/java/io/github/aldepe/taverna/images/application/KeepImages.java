package io.github.aldepe.taverna.images.application;

import io.github.aldepe.taverna.images.ImageLibrary;
import io.github.aldepe.taverna.images.application.ImageFilesPort.Version;
import io.github.aldepe.taverna.images.domain.Image;
import io.github.aldepe.taverna.images.domain.ImageKind;
import io.github.aldepe.taverna.images.domain.ImageProblem;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import java.time.Clock;

/** What the other modules can do with the images. */
@UseCase
public class KeepImages implements ImageLibrary {

    private final ImageRepositoryPort images;
    private final ImageFilesPort files;
    private final NewImages newImages;

    public KeepImages(ImageRepositoryPort images, ImageFilesPort files, Clock clock) {
        this.images = images;
        this.files = files;
        this.newImages = new NewImages(images, files, clock);
    }

    @Override
    public MapImage keepMap(CampaignId campaign, String name, byte[] content, byte[] small) {
        var image = keep(campaign, ImageKind.MAP, name, content, small);
        return new MapImage(image.id(), image.file().width(), image.file().height());
    }

    @Override
    public ImageId keepPicture(CampaignId campaign, String name, byte[] content, byte[] small) {
        return keep(campaign, ImageKind.PICTURE, name, content, small).id();
    }

    private Image keep(CampaignId campaign, ImageKind kind, String name, byte[] content, byte[] small) {
        var image = newImages.keep(campaign, kind, name, content);
        // The small one is given to the browsers too, and with the type of the other one.
        if (Image.checked(ImageKind.TOKEN, small).format() != image.file().format()) {
            throw new RefusedException(ImageProblem.NOT_AN_IMAGE);
        }
        files.save(image, Version.SMALL, small);
        return image;
    }

    @Override
    public void checkToken(CampaignId campaign, ImageId id) {
        images.find(id)
                .filter(image -> image.campaign().equals(campaign) && image.kind() == ImageKind.TOKEN)
                .orElseThrow(() -> new RefusedException(ImageProblem.IMAGE_NOT_FOUND));
    }

    @Override
    public void delete(ImageId id) {
        images.find(id).ifPresent(image -> {
            images.delete(id);
            files.delete(image);
        });
    }
}
