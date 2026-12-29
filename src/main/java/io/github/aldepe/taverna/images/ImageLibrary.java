package io.github.aldepe.taverna.images;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;

/** For the modules that show images. They decide who can add and take away each one. */
public interface ImageLibrary {

    /** The size comes from the file, whatever the request says. */
    record MapImage(ImageId id, int width, int height) {}

    /** Checks the image of a map and keeps it, with a small one for the lists. */
    MapImage keepMap(CampaignId campaign, String name, byte[] image, byte[] small);

    /** The same for something to look at. */
    ImageId keepPicture(CampaignId campaign, String name, byte[] image, byte[] small);

    /** Refuses when the campaign has no such image for its tokens. */
    void checkToken(CampaignId campaign, ImageId image);

    void delete(ImageId image);
}
