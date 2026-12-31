package io.github.aldepe.taverna.atlas.application;

import io.github.aldepe.taverna.atlas.domain.AtlasProblem;
import io.github.aldepe.taverna.atlas.domain.WorldMap;
import io.github.aldepe.taverna.images.ImageLibrary;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.story.Places;
import java.time.Clock;
import java.util.Optional;

/** The players do not know anything about it until the DM shows it. */
@UseCase
public class AddWorldMap {

    static final int MAX_MAPS = 50;

    private final Cartographer cartographer;
    private final AtlasRepositoryPort atlas;
    private final Places places;
    private final ImageLibrary images;
    private final Clock clock;

    AddWorldMap(Cartographer cartographer, AtlasRepositoryPort atlas, Places places, ImageLibrary images, Clock clock) {
        this.cartographer = cartographer;
        this.atlas = atlas;
        this.places = places;
        this.images = images;
        this.clock = clock;
    }

    public WorldMap execute(
            CampaignId campaign, AccountId who, String name, Optional<PageId> place, byte[] content, byte[] small) {
        cartographer.turnOfDm(campaign, who);
        if (atlas.in(campaign).size() >= MAX_MAPS) {
            throw new RefusedException(AtlasProblem.TOO_MANY_WORLD_MAPS);
        }
        place.ifPresent(it -> places.check(campaign, it));
        var image = images.keepMap(campaign, name, content, small);
        var map = WorldMap.createdAt(clock.instant(), campaign, name, image.id(), image.width(), image.height(), place);
        cartographer.change(map, () -> atlas.add(map));
        return map;
    }
}
