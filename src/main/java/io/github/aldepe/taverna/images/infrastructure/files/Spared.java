package io.github.aldepe.taverna.images.infrastructure.files;

import io.github.aldepe.taverna.images.domain.Shelf;
import io.github.aldepe.taverna.platform.WithTransaction;
import io.github.aldepe.taverna.shared.ImageId;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/**
 * The files that stay although their rows are deleted, because somebody keeps what has gone. It is only known at the end of
 * the transaction, and by then the images have already been deleted, so both sides share this until it ends.
 */
final class Spared {

    private final Set<ImageId> images = new HashSet<>();
    private final Set<Shelf> shelves = new HashSet<>();

    private Spared() {}

    static Spared inThisTransaction() {
        return WithTransaction.shared(Spared.class, Spared::new);
    }

    void add(Collection<ImageId> some) {
        images.addAll(some);
    }

    void add(Shelf shelf) {
        shelves.add(shelf);
    }

    boolean has(ImageId image) {
        return images.contains(image);
    }

    boolean has(Shelf shelf) {
        return shelves.contains(shelf);
    }
}
