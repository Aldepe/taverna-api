package io.github.aldepe.taverna.images;

import io.github.aldepe.taverna.shared.Area;
import io.github.aldepe.taverna.shared.ImageId;
import java.util.List;

/**
 * For the modules that cover a part of an image. It is cut in pieces once, as its mesh says, and after that each person
 * gets the pieces without what they have not seen.
 */
public interface ImagePieces {

    boolean areThere(ImageId image);

    /** All of them at once, in the order in which one reads. If they were already there, nothing changes. */
    void keep(ImageId image, List<byte[]> pieces);

    /** Only what is inside of the area can be told. The rest is as if it had never been painted. */
    byte[] piece(ImageId image, int column, int row, Area seen);
}
