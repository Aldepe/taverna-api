package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.images.ImageAudience;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.shared.Viewer;

/** Tells the images which ones the players have in front of them. The map under the fog goes in pieces. */
@UseCase
public class ShowTableImages implements ImageAudience {

    private final GameTableRepositoryPort tables;
    private final TokenRepositoryPort tokens;

    public ShowTableImages(GameTableRepositoryPort tables, TokenRepositoryPort tokens) {
        this.tables = tables;
        this.tokens = tokens;
    }

    @Override
    public boolean shows(ImageId image, AccountId player) {
        var viewer = new Viewer(player, false);
        return tables.shows(image) || tokens.onTableWith(image).stream().anyMatch(token -> token.visibleTo(viewer));
    }
}
