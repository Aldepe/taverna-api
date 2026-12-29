package io.github.aldepe.taverna.tabletop.domain;

import java.util.List;

/** A map with everything on it, at the moment of the last change that its stamp says. */
public record MapContents(OpenMap map, List<Token> tokens, List<Drawing> drawings, long stamp) {

    public MapContents {
        tokens = List.copyOf(tokens);
        drawings = List.copyOf(drawings);
    }

    public MapContents seenBy(Viewer viewer) {
        return new MapContents(
                map,
                tokens.stream().filter(token -> token.visibleTo(viewer)).toList(),
                drawings.stream().filter(drawing -> drawing.visibleTo(viewer)).toList(),
                stamp);
    }
}
