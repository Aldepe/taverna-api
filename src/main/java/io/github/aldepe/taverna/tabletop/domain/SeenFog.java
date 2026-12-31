package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.Area;
import java.util.Objects;
import java.util.Optional;

/**
 * What covers a map, as somebody gets to know it: what they have in front of them, and what they only remember. All that
 * there is behind it is for the DM.
 */
public record SeenFog(Area clear, Area dim, Optional<Fog> backstage) {
    public SeenFog {
        Objects.requireNonNull(clear, "clear");
        Objects.requireNonNull(dim, "dim");
        Objects.requireNonNull(backstage, "backstage");
    }
}
