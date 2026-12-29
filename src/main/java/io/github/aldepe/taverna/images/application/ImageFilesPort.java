package io.github.aldepe.taverna.images.application;

import io.github.aldepe.taverna.images.domain.Image;
import io.github.aldepe.taverna.shared.CampaignId;
import java.io.InputStream;

/** Where the images themselves are. What is saved and deleted here ends like the rest of the use case. */
public interface ImageFilesPort {

    enum Version {
        WHOLE,
        /** For the lists. The images of the tokens are already small. */
        SMALL
    }

    void save(Image image, Version version, byte[] content);

    InputStream open(Image image, Version version);

    void delete(Image image);

    void deleteAll(CampaignId campaign);
}
