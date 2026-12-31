package io.github.aldepe.taverna.atlas.application;

import io.github.aldepe.taverna.atlas.domain.AtlasProblem;
import io.github.aldepe.taverna.atlas.domain.Banner;
import io.github.aldepe.taverna.atlas.domain.OpenWorldMap;
import io.github.aldepe.taverna.atlas.domain.Pin;
import io.github.aldepe.taverna.atlas.domain.Spot;
import io.github.aldepe.taverna.atlas.domain.WorldMap;
import io.github.aldepe.taverna.atlas.domain.WorldMapChanged;
import io.github.aldepe.taverna.atlas.domain.WorldMapId;
import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Helper;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Viewer;
import io.github.aldepe.taverna.story.Places;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Where every change of the maps of the world begins and ends: who is asking, whose turn it is, and how everybody finds
 * out. It looks at the maps before and after, so no use case has to think about what each player had seen.
 */
@Helper
final class Cartographer {

    private final CampaignSeats seats;
    private final AtlasRepositoryPort atlas;
    private final Places places;
    private final AtlasEventsPort events;

    Cartographer(CampaignSeats seats, AtlasRepositoryPort atlas, Places places, AtlasEventsPort events) {
        this.seats = seats;
        this.atlas = atlas;
        this.places = places;
        this.events = events;
    }

    Viewer member(CampaignId campaign, AccountId who) {
        return new Viewer(who, seats.asMember(campaign, who).dm());
    }

    void asDm(CampaignId campaign, AccountId who) {
        seats.asDm(campaign, who);
    }

    /** Only the DM changes the maps. In each campaign the changes wait for each other, so they have an order. */
    void turnOfDm(CampaignId campaign, AccountId who) {
        asDm(campaign, who);
        atlas.hold(campaign);
    }

    WorldMap map(CampaignId campaign, WorldMapId id) {
        return atlas.find(campaign, id).orElseThrow(() -> new RefusedException(AtlasProblem.WORLD_MAP_NOT_FOUND));
    }

    OpenWorldMap open(WorldMap map) {
        var pins = atlas.pinsOn(map.id());
        return new OpenWorldMap(
                map,
                pins,
                atlas.routesOn(map.id()),
                atlas.banner(map.campaign()),
                places.known(map.campaign(), namesOf(List.of(map), pins))::to);
    }

    List<OpenWorldMap> openAll(CampaignId campaign) {
        var maps = atlas.in(campaign);
        var pins = atlas.pinsIn(campaign);
        var routes = atlas.routesIn(campaign);
        var banner = atlas.banner(campaign);
        var known = places.known(
                campaign,
                namesOf(maps, pins.values().stream().flatMap(List::stream).toList()));
        return maps.stream()
                .map(map -> new OpenWorldMap(
                        map,
                        pins.getOrDefault(map.id(), List.of()),
                        routes.getOrDefault(map.id(), List.of()),
                        banner,
                        known::to))
                .toList();
    }

    private static List<PageId> namesOf(Collection<WorldMap> maps, Collection<Pin> pins) {
        return Stream.concat(
                        maps.stream().flatMap(map -> map.place().stream()),
                        pins.stream().map(Pin::place))
                .distinct()
                .toList();
    }

    /** Does something and then tells each person what is new for them. The group has gone along the way, if it moved. */
    void change(CampaignId campaign, Collection<WorldMapId> which, List<Spot> way, Runnable work) {
        var before = open(campaign, which);
        work.run();
        var after = open(campaign, which);
        before.forEach((id, old) -> events.publish(new WorldMapChanged(campaign, id, old, after.get(id), way)));
    }

    void change(WorldMap map, Runnable work) {
        change(map.campaign(), List.of(map.id()), List.of(), work);
    }

    private Map<WorldMapId, Optional<OpenWorldMap>> open(CampaignId campaign, Collection<WorldMapId> which) {
        var open = new LinkedHashMap<WorldMapId, Optional<OpenWorldMap>>();
        which.forEach(id ->
                open.computeIfAbsent(id, same -> atlas.find(campaign, same).map(this::open)));
        return open;
    }

    /** The one where the group is now is also different, if it is another one. */
    void carry(CampaignId campaign, Optional<Banner> banner, List<Spot> way, Runnable work) {
        var which = new ArrayList<WorldMapId>();
        atlas.banner(campaign).map(Banner::map).ifPresent(which::add);
        banner.map(Banner::map).ifPresent(which::add);
        change(campaign, which, way, () -> {
            atlas.carry(campaign, banner);
            work.run();
        });
    }
}
