package io.github.aldepe.taverna.tabletop.domain;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * A map with everything on it that somebody can see, at the moment of the last change that its stamp says. The walls are
 * only for the DM.
 */
public record SeenMap(
        BattleMap map,
        List<SeenToken> tokens,
        List<Drawing> drawings,
        Optional<SeenFog> fog,
        List<Wall> walls,
        Optional<SeenCombat> combat,
        long stamp) {

    public SeenMap {
        Objects.requireNonNull(map, "map");
        Objects.requireNonNull(fog, "fog");
        Objects.requireNonNull(combat, "combat");
        tokens = List.copyOf(tokens);
        drawings = List.copyOf(drawings);
        walls = List.copyOf(walls);
    }
}
