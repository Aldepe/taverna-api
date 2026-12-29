package io.github.aldepe.taverna.tabletop.domain;

import java.util.Objects;

/** How a drawing looks. The web decides which exact tone and how many pixels each of these is. */
public record Ink(Colour colour, Thickness thickness, boolean filled) {

    public Ink {
        Objects.requireNonNull(colour, "colour");
        Objects.requireNonNull(thickness, "thickness");
    }
}
