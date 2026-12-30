package io.github.aldepe.taverna.images.application;

import io.github.aldepe.taverna.campaigns.CampaignChanges;
import io.github.aldepe.taverna.identity.AccountRemoval;
import io.github.aldepe.taverna.images.domain.Shelf.OfAccount;
import io.github.aldepe.taverna.images.domain.Shelf.OfCampaign;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;

/** The rows of a deleted campaign or account go by themselves, but the files do not. */
@UseCase
public class ForgetImages implements CampaignChanges, AccountRemoval {

    private final ImageFilesPort files;

    public ForgetImages(ImageFilesPort files) {
        this.files = files;
    }

    @Override
    public void deleted(CampaignId campaign) {
        files.deleteAll(new OfCampaign(campaign));
    }

    @Override
    public void beforeDeleting(AccountId account) {
        files.deleteAll(new OfAccount(account));
    }
}
