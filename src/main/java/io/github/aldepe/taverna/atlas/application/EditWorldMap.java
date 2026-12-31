package io.github.aldepe.taverna.atlas.application;

import io.github.aldepe.taverna.atlas.domain.WorldMapId;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.story.Places;
import java.util.Optional;

/** What it is called, which place it is, how big it is, and whether the players can see it. */
@UseCase
public class EditWorldMap {

    private final Cartographer cartographer;
    private final AtlasRepositoryPort atlas;
    private final Places places;

    EditWorldMap(Cartographer cartographer, AtlasRepositoryPort atlas, Places places) {
        this.cartographer = cartographer;
        this.atlas = atlas;
        this.places = places;
    }

    public void execute(
            CampaignId campaign,
            WorldMapId id,
            AccountId who,
            String name,
            Optional<PageId> place,
            Optional<Double> kilometres,
            boolean shown,
            int version) {
        cartographer.turnOfDm(campaign, who);
        var map = cartographer.map(campaign, id);
        place.ifPresent(it -> places.check(campaign, it));
        var edited = map.edited(name, place, kilometres, shown, version);
        cartographer.change(map, () -> atlas.save(edited));
    }
}
