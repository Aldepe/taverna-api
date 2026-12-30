package io.github.aldepe.taverna.atlas.application;

import io.github.aldepe.taverna.images.ImageAudience;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.UseCase;

/** Tells the images which maps of the world the players can see whole. The ones with fog go in pieces. */
@UseCase
public class ShowWorldImages implements ImageAudience {

    private final AtlasRepositoryPort atlas;

    public ShowWorldImages(AtlasRepositoryPort atlas) {
        this.atlas = atlas;
    }

    @Override
    public boolean shows(ImageId image, AccountId player) {
        return atlas.shows(image);
    }
}
