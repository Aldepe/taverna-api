package io.github.aldepe.taverna.atlas.application;

import io.github.aldepe.taverna.atlas.domain.AtlasProblem;
import io.github.aldepe.taverna.atlas.domain.Banner;
import io.github.aldepe.taverna.atlas.domain.OpenWorldMap;
import io.github.aldepe.taverna.atlas.domain.Pin;
import io.github.aldepe.taverna.atlas.domain.RouteId;
import io.github.aldepe.taverna.atlas.domain.Spot;
import io.github.aldepe.taverna.atlas.domain.WorldMapId;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.List;
import java.util.Optional;

/** The banner of the group goes over the map, and they get to know the lands that it goes by. */
@UseCase
public class Travel {

    static final int MAX_ROUTES = 60;

    private final Cartographer cartographer;
    private final AtlasRepositoryPort atlas;

    Travel(Cartographer cartographer, AtlasRepositoryPort atlas) {
        this.cartographer = cartographer;
        this.atlas = atlas;
    }

    /** By these routes, one after the other. Without any, straight there. */
    public void to(CampaignId campaign, WorldMapId id, AccountId who, PageId place, List<RouteId> by) {
        cartographer.turnOfDm(campaign, who);
        var map = cartographer.open(cartographer.map(campaign, id));
        var pin = map.pin(place).orElseThrow(() -> new RefusedException(AtlasProblem.PIN_NOT_FOUND));
        var way = by.isEmpty() ? straight(map, pin.at()) : along(map, pin, by);
        go(map, new Banner(id, pin.at(), Optional.of(place)), way);
    }

    /** Somewhere without a name. */
    public void to(CampaignId campaign, WorldMapId id, AccountId who, Spot wanted) {
        cartographer.turnOfDm(campaign, who);
        var map = cartographer.open(cartographer.map(campaign, id));
        var spot = map.map().inside(wanted);
        go(map, new Banner(id, spot, Optional.empty()), straight(map, spot));
    }

    /** They come from another map, or it is the first time. */
    private static List<Spot> straight(OpenWorldMap map, Spot there) {
        return map.banner().map(banner -> List.of(banner.at(), there)).orElse(List.of(there));
    }

    private static List<Spot> along(OpenWorldMap map, Pin there, List<RouteId> by) {
        return map.banner()
                .flatMap(Banner::place)
                .filter(from -> by.size() <= MAX_ROUTES)
                .flatMap(from -> map.along(from, by, there.place()))
                .orElseThrow(() -> new RefusedException(AtlasProblem.WAY_NOT_VALID));
    }

    private void go(OpenWorldMap map, Banner banner, List<Spot> way) {
        var explored = map.map().explored().map(it -> it.along(way));
        cartographer.carry(
                map.map().campaign(),
                Optional.of(banner),
                way,
                () -> explored.ifPresent(it -> atlas.save(map.map().exploring(Optional.of(it)))));
    }

    /** They are not on any map. */
    public void stop(CampaignId campaign, AccountId who) {
        cartographer.turnOfDm(campaign, who);
        cartographer.carry(campaign, Optional.empty(), List.of(), () -> {});
    }
}
