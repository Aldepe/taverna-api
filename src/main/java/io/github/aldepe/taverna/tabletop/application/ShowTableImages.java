package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.images.ImageAudience;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.UseCase;

/** Tells the images which ones the players have in front of them. */
@UseCase
public class ShowTableImages implements ImageAudience {

    private final GameTableRepositoryPort tables;

    public ShowTableImages(GameTableRepositoryPort tables) {
        this.tables = tables;
    }

    @Override
    public boolean shows(ImageId image, AccountId player) {
        return tables.shows(image, player);
    }
}
