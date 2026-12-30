package io.github.aldepe.taverna.atlas.domain;

import io.github.aldepe.taverna.shared.PageId;
import java.util.List;
import java.util.Optional;

/** What is new for somebody after a change. */
public sealed interface AtlasNews {

    /** They cannot see it any more, or it is not there. */
    record WorldMapGone(WorldMapId map) implements AtlasNews {}

    /**
     * Only what is different comes. The map itself has no list of what is on it. The way is the one that the group has
     * just gone along, and it is empty when they have not moved.
     */
    record WorldMapNews(
            WorldMapId id,
            Optional<WorldMap> map,
            List<Pin> pins,
            List<PageId> pinsGone,
            List<Route> routes,
            List<RouteId> routesGone,
            Optional<Banner> banner,
            boolean bannerGone,
            List<Spot> way)
            implements AtlasNews {

        public WorldMapNews {
            pins = List.copyOf(pins);
            pinsGone = List.copyOf(pinsGone);
            routes = List.copyOf(routes);
            routesGone = List.copyOf(routesGone);
            way = List.copyOf(way);
        }

        boolean isNothing() {
            return map.isEmpty()
                    && pins.isEmpty()
                    && pinsGone.isEmpty()
                    && routes.isEmpty()
                    && routesGone.isEmpty()
                    && banner.isEmpty()
                    && !bannerGone;
        }
    }
}
