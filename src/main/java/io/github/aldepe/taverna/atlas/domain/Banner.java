package io.github.aldepe.taverna.atlas.domain;

import io.github.aldepe.taverna.shared.PageId;
import java.util.Objects;
import java.util.Optional;

/** Where the group is. There is only one, because they travel together. Between two places it is not at any of them. */
public record Banner(WorldMapId map, Spot at, Optional<PageId> place) {
    public Banner {
        Objects.requireNonNull(map, "map");
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(place, "place");
    }

    public boolean isOn(WorldMapId other) {
        return map.equals(other);
    }
}
