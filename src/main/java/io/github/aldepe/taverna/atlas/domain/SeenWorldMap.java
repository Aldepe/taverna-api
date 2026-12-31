package io.github.aldepe.taverna.atlas.domain;

import java.util.List;
import java.util.Optional;

/** What somebody can see of a map of the world. */
public record SeenWorldMap(WorldMap map, List<Pin> pins, List<Route> routes, Optional<Banner> banner) {
    public SeenWorldMap {
        pins = List.copyOf(pins);
        routes = List.copyOf(routes);
    }
}
