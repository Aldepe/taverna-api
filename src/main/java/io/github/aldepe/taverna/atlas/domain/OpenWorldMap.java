package io.github.aldepe.taverna.atlas.domain;

import static java.util.stream.Collectors.toMap;

import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.Viewer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * A map of the world with everything on it. What each person sees of it is decided here and nowhere else. A player only
 * gets the places that they have been told about, and only where the map is not covered: they do not even know how many
 * there are left. A route needs both of its ends, and nothing of it can go under the fog.
 */
public record OpenWorldMap(
        WorldMap map, List<Pin> pins, List<Route> routes, Optional<Banner> banner, KnownPlaces known) {

    public OpenWorldMap {
        Objects.requireNonNull(map, "map");
        Objects.requireNonNull(known, "known");
        pins = List.copyOf(pins);
        routes = List.copyOf(routes);
        banner = banner.filter(it -> it.isOn(map.id()));
    }

    /** Nothing for a player when the DM has not shown it. */
    public Optional<SeenWorldMap> seenBy(Viewer viewer) {
        if (viewer.dm()) {
            return Optional.of(new SeenWorldMap(map, pins, routes, banner));
        }
        if (!map.shown()) {
            return Optional.empty();
        }
        var seen = pins.stream().filter(pin -> sees(viewer, pin)).collect(toMap(Pin::place, Function.identity()));
        return Optional.of(new SeenWorldMap(
                map.forThePlayers(map.place().filter(place -> known.to(viewer, place))),
                pins.stream().filter(pin -> seen.containsKey(pin.place())).toList(),
                routes.stream().filter(route -> sees(seen, route)).toList(),
                // They always know where they are, but not what this place is called.
                banner.map(it -> new Banner(it.map(), it.at(), it.place().filter(seen::containsKey)))));
    }

    private boolean sees(Viewer viewer, Pin pin) {
        return isUncovered(pin.at()) && known.to(viewer, pin.place());
    }

    private boolean sees(Map<PageId, Pin> seen, Route route) {
        return seen.containsKey(route.from())
                && seen.containsKey(route.to())
                && pointsOf(route).allMatch(this::isUncovered);
    }

    private boolean isUncovered(Spot spot) {
        return map.explored().map(it -> it.has(spot)).orElse(true);
    }

    public Optional<Pin> pin(PageId place) {
        return pins.stream().filter(pin -> pin.place().equals(place)).findFirst();
    }

    public Optional<Route> route(RouteId id) {
        return routes.stream().filter(route -> route.id().equals(id)).findFirst();
    }

    /** By where one goes when taking these routes one after the other. Nothing when they do not take there. */
    public Optional<List<Spot>> along(PageId from, List<RouteId> by, PageId to) {
        var way = new ArrayList<Spot>();
        var here = pin(from);
        for (var id : by) {
            var place = here.map(Pin::place).orElse(null);
            var next = route(id).filter(route -> route.goesBy(place)).orElse(null);
            if (next == null) {
                return Optional.empty();
            }
            var forwards = next.from().equals(place);
            way.add(here.get().at());
            way.addAll(forwards ? next.bends() : next.bends().reversed());
            here = pin(forwards ? next.to() : next.from());
        }
        var end = here.filter(pin -> pin.place().equals(to));
        end.ifPresent(pin -> way.add(pin.at()));
        return end.map(pin -> way);
    }

    /** The bends, with the two places where it ends. */
    public Stream<Spot> pointsOf(Route route) {
        return Stream.of(
                        pin(route.from()).stream().map(Pin::at),
                        route.bends().stream(),
                        pin(route.to()).stream().map(Pin::at))
                .flatMap(Function.identity());
    }
}
