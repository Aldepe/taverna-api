package io.github.aldepe.taverna.shared;

import java.util.Objects;
import java.util.UUID;

public record ImageId(UUID value) {

    public ImageId {
        Objects.requireNonNull(value, "value");
    }

    public static ImageId random() {
        return new ImageId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
