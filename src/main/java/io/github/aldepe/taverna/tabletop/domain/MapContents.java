package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.Viewer;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** A map with everything on it. */
public record MapContents(
        OpenMap map, List<Token> tokens, List<Drawing> drawings, List<Wall> walls, Optional<Combat> combat) {

    public MapContents {
        Objects.requireNonNull(map, "map");
        Objects.requireNonNull(combat, "combat");
        tokens = List.copyOf(tokens);
        drawings = List.copyOf(drawings);
        walls = List.copyOf(walls);
    }

    /** With the table as it was just before looking at the map. */
    public SeenMap seenBy(Viewer viewer, GameTable table) {
        return new SeenMap(
                map.map(),
                tokens.stream()
                        .filter(token -> token.visibleTo(viewer))
                        .map(token -> token.seenBy(viewer, table.healthRules()))
                        .toList(),
                drawings.stream().filter(drawing -> drawing.visibleTo(viewer)).toList(),
                map.fog().map(fog -> fog.seenBy(viewer)),
                viewer.dm() ? walls : List.of(),
                combat.flatMap(it -> it.seenBy(viewer)),
                table.stamp());
    }
}
