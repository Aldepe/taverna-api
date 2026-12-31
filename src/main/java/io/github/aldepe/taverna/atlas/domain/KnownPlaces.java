package io.github.aldepe.taverna.atlas.domain;

import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.Viewer;

/** Who has been told about each place. The story is the one that knows. */
@FunctionalInterface
public interface KnownPlaces {
    boolean to(Viewer viewer, PageId place);
}
