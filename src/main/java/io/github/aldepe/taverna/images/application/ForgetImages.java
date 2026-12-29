package io.github.aldepe.taverna.images.application;

import io.github.aldepe.taverna.campaigns.CampaignChanges;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;

/** The rows of a deleted campaign go by themselves, but the files do not. */
@UseCase
public class ForgetImages implements CampaignChanges {

    private final ImageFilesPort files;

    public ForgetImages(ImageFilesPort files) {
        this.files = files;
    }

    @Override
    public void deleted(CampaignId campaign) {
        files.deleteAll(campaign);
    }
}
