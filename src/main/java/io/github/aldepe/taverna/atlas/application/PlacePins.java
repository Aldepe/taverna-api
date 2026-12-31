package io.github.aldepe.taverna.atlas.application;

import io.github.aldepe.taverna.atlas.domain.AtlasProblem;
import io.github.aldepe.taverna.atlas.domain.Banner;
import io.github.aldepe.taverna.atlas.domain.Pin;
import io.github.aldepe.taverna.atlas.domain.WorldMapId;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.story.Places;
import java.util.Optional;

/** Puts the places of the story on a map. Each one can only be once on the same map. */
@UseCase
public class PlacePins {

    static final int MAX_PINS = 400;

    private final Cartographer cartographer;
    private final AtlasRepositoryPort atlas;
    private final Places places;

    PlacePins(Cartographer cartographer, AtlasRepositoryPort atlas, Places places) {
        this.cartographer = cartographer;
        this.atlas = atlas;
        this.places = places;
    }

    /** If it was already there, it moves or it looks different. When the group is at that place, they go with it. */
    public void put(CampaignId campaign, WorldMapId id, AccountId who, Pin wanted) {
        cartographer.turnOfDm(campaign, who);
        var map = cartographer.map(campaign, id);
        var pin = new Pin(wanted.place(), map.inside(wanted.at()), wanted.mark(), wanted.size(), wanted.turn());
        var pins = atlas.pinsOn(id);
        if (pins.stream().noneMatch(it -> it.place().equals(pin.place()))) {
            places.check(campaign, pin.place());
            if (pins.size() >= MAX_PINS) {
                throw new RefusedException(AtlasProblem.TOO_MANY_PINS);
            }
        }
        cartographer.change(map, () -> {
            atlas.put(id, pin);
            atlas.banner(campaign)
                    .filter(banner -> banner.isOn(id)
                            && banner.place().filter(pin.place()::equals).isPresent())
                    .ifPresent(banner -> atlas.carry(campaign, Optional.of(new Banner(id, pin.at(), banner.place()))));
        });
    }

    /** It is still in the story. The routes that went there are not on the map any more. */
    public void takeOut(CampaignId campaign, WorldMapId id, AccountId who, PageId place) {
        cartographer.turnOfDm(campaign, who);
        var map = cartographer.map(campaign, id);
        cartographer.change(map, () -> {
            atlas.takeOut(id, place);
            atlas.banner(campaign)
                    .filter(banner -> banner.isOn(id)
                            && banner.place().filter(place::equals).isPresent())
                    .ifPresent(banner ->
                            atlas.carry(campaign, Optional.of(new Banner(id, banner.at(), Optional.empty()))));
        });
    }
}
