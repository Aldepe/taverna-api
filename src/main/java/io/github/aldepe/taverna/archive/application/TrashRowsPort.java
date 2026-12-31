package io.github.aldepe.taverna.archive.application;

import io.github.aldepe.taverna.archive.domain.Parcel;
import io.github.aldepe.taverna.images.ImageFiles.Stored;
import io.github.aldepe.taverna.shared.Deletable;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** The rows of what somebody deletes, wherever they are. */
public interface TrashRowsPort {

    /**
     * Looks at everything that could go away with it. What it gives back is asked after deleting, and says what has really
     * gone.
     */
    Supplier<Parcel> watch(Deletable kind, UUID id);

    /** Puts them back. Refuses when what they were in is not there. */
    void putBack(Deletable kind, UUID id, Parcel parcel);

    List<Stored> imagesIn(Parcel parcel);
}
