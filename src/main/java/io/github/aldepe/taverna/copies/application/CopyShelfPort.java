package io.github.aldepe.taverna.copies.application;

import io.github.aldepe.taverna.copies.domain.Copy;
import java.util.List;
import java.util.Optional;

/** The places where the copies are. */
public interface CopyShelfPort {

    /** Only the complete ones, the newest first. */
    List<Copy> all();

    /** Where they also have to be, besides this PC. */
    Optional<String> otherPlace();

    /** In both places, with the images that no other copy needs. */
    void forget(List<Copy> copies);
}
