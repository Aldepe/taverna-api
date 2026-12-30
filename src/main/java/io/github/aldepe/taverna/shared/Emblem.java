package io.github.aldepe.taverna.shared;

import java.util.Objects;
import java.util.regex.Pattern;

/** A medal without an image: one of the drawings that the web has, on a colour. */
public record Emblem(String drawing, Enamel enamel) {

    private static final Pattern NAME = Pattern.compile("[a-z0-9-]{1,40}");

    public Emblem {
        Objects.requireNonNull(enamel, "enamel");
        if (!NAME.matcher(drawing).matches()) {
            throw new IllegalArgumentException("There is no drawing with this name: " + drawing);
        }
    }
}
