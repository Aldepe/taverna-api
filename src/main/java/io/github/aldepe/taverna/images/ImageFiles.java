package io.github.aldepe.taverna.images;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * For whoever takes whole campaigns from one place to another, or keeps what somebody has deleted. An image can be several
 * files: itself, a small one and the pieces that it has been cut in.
 */
public interface ImageFiles {

    /** What has to be known about an image to find its files. It is of a campaign or of somebody. */
    record Stored(
            ImageId id,
            Optional<CampaignId> campaign,
            Optional<AccountId> owner,
            boolean hasSmallOne,
            boolean cut,
            int width,
            int height) {}

    /** The names of its files, which are the same in every Taverna. */
    List<String> partsOf(Stored image);

    InputStream open(Stored image, String part) throws IOException;

    /** If the transaction does not end well, the file goes away. */
    void write(Stored image, String part, InputStream content) throws IOException;

    /** Refuses when there are too many, or when any of their files is not an image or is not the one that the database says. */
    void check(Collection<ImageId> images);

    /** The rows of these ones are deleted in this transaction, and their files have to stay. */
    void spare(Collection<ImageId> images);

    void spareAllOf(CampaignId campaign);

    /** They do not have to stay any more. */
    void forget(Collection<Stored> images);

    void forgetAllOf(CampaignId campaign);

    /** The same ones in another folder, such as the one of a copy. */
    ImageFiles in(Path folder);
}
