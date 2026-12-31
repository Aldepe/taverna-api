package io.github.aldepe.taverna.atlas.application;

import io.github.aldepe.taverna.archive.Trash;
import io.github.aldepe.taverna.archive.Trash.Discard;
import io.github.aldepe.taverna.atlas.domain.WorldMapId;
import io.github.aldepe.taverna.images.ImageLibrary;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Deletable;
import io.github.aldepe.taverna.shared.UseCase;

/** With its image and its routes. The places are still in the story. */
@UseCase
public class DeleteWorldMap {

    private final Cartographer cartographer;
    private final AtlasRepositoryPort atlas;
    private final ImageLibrary images;
    private final Trash trash;

    DeleteWorldMap(Cartographer cartographer, AtlasRepositoryPort atlas, ImageLibrary images, Trash trash) {
        this.cartographer = cartographer;
        this.atlas = atlas;
        this.images = images;
        this.trash = trash;
    }

    public void execute(CampaignId campaign, WorldMapId id, AccountId who) {
        cartographer.turnOfDm(campaign, who);
        var map = cartographer.map(campaign, id);
        trash.keeping(Discard.of(campaign, who, Deletable.WORLD_MAP, id.value(), map.name()), () -> {
            cartographer.change(map, () -> atlas.delete(id));
            images.delete(map.image());
        });
    }
}
