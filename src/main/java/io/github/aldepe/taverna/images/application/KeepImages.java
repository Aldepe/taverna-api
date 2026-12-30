package io.github.aldepe.taverna.images.application;

import io.github.aldepe.taverna.images.ImageLibrary;
import io.github.aldepe.taverna.images.application.ImageFilesPort.Version;
import io.github.aldepe.taverna.images.domain.Image;
import io.github.aldepe.taverna.images.domain.ImageKind;
import io.github.aldepe.taverna.images.domain.ImageProblem;
import io.github.aldepe.taverna.images.domain.Shelf.OfAccount;
import io.github.aldepe.taverna.images.domain.Shelf.OfCampaign;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import java.io.IOException;
import java.io.UncheckedIOException;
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
        var image = newImages.keep(new OfCampaign(campaign), kind, name, content);
        // The small one is given to the browsers too, and with the type of the other one.
        if (Image.checked(ImageKind.TOKEN, small).format() != image.file().format()) {
            throw new RefusedException(ImageProblem.NOT_AN_IMAGE);
        }
        files.save(image, Version.SMALL, small);
        return image;
    }

    @Override
    public ImageId keepFace(AccountId owner, String name, byte[] content) {
        return newImages
                .keep(new OfAccount(owner), ImageKind.TOKEN, name, content)
                .id();
    }

    @Override
    public ImageId keepToken(CampaignId campaign, String name, byte[] content) {
        return newImages
                .keep(new OfCampaign(campaign), ImageKind.TOKEN, name, content)
                .id();
    }

    @Override
    public ImageId faceIn(CampaignId campaign, ImageId face) {
        return images.copyIn(campaign, face)
                .orElseGet(() -> images.find(face)
                        .map(original -> newImages.copy(original, new OfCampaign(campaign), contentOf(original)))
                        .orElseThrow(() -> new RefusedException(ImageProblem.IMAGE_NOT_FOUND)))
                .id();
    }

    private byte[] contentOf(Image image) {
        try (var content = files.open(image, Version.WHOLE)) {
            return content.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void checkToken(CampaignId campaign, ImageId id) {
        images.find(id)
                .filter(image -> image.shelf().equals(new OfCampaign(campaign)) && image.kind() == ImageKind.TOKEN)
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
