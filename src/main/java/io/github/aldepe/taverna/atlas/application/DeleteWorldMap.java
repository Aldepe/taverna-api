package io.github.aldepe.taverna.atlas.application;

import io.github.aldepe.taverna.atlas.domain.WorldMapId;
import io.github.aldepe.taverna.images.ImageLibrary;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;

/** With its image and its routes. The places are still in the story. */
@UseCase
public class DeleteWorldMap {

    private final Cartographer cartographer;
    private final AtlasRepositoryPort atlas;
    private final ImageLibrary images;

    DeleteWorldMap(Cartographer cartographer, AtlasRepositoryPort atlas, ImageLibrary images) {
        this.cartographer = cartographer;
        this.atlas = atlas;
        this.images = images;
    }

    public void execute(CampaignId campaign, WorldMapId id, AccountId who) {
        cartographer.turnOfDm(campaign, who);
        var map = cartographer.map(campaign, id);
        cartographer.change(map, () -> atlas.delete(id));
        images.delete(map.image());
    }
}
