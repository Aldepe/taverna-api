package io.github.aldepe.taverna.images;

import io.github.aldepe.taverna.shared.AccountId;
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

    /** The face of something that belongs to a person and not to a campaign. */
    ImageId keepFace(AccountId owner, String name, byte[] image);

    /**
     * The same face, but among the ones of a campaign, where its players can see it. However many times it is asked for,
     * there is only one copy in each.
     */
    ImageId faceIn(CampaignId campaign, ImageId face);

    /** One for the medal of a character. It is kept among the ones that the DM has for the tokens. */
    ImageId keepToken(CampaignId campaign, String name, byte[] image);

    /** Refuses when the campaign has no such image for its tokens. */
    void checkToken(CampaignId campaign, ImageId image);

    void delete(ImageId image);
}
