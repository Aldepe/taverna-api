package io.github.aldepe.taverna.archive.application;

import io.github.aldepe.taverna.archive.domain.Parcel;
import io.github.aldepe.taverna.archive.domain.SavedCampaign;
import io.github.aldepe.taverna.images.ImageFiles;
import io.github.aldepe.taverna.images.ImageFiles.Stored;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;

/** How a campaign is written in a file. */
public interface CampaignFilePort {

    void write(Path file, SavedCampaign about, Parcel rows, List<Stored> images, ImageFiles from);

    /** Refuses when it is not one, or when somebody has damaged it. */
    Opened open(Path file);

    /** It has to be closed, because the images are read from it little by little. */
    interface Opened extends AutoCloseable {

        SavedCampaign about();

        RowSource rows();

        InputStream image(Stored image, String part) throws IOException;

        @Override
        void close();
    }
}
