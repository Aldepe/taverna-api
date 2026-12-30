package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.campaigns.CampaignChanges;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;

/** What had been shown only to somebody who leaves is not shown to anybody. Their notes stay, in case they come back. */
@UseCase
public class ForgetReader implements CampaignChanges {

    private final PageRepositoryPort pages;
    private final TieRepositoryPort ties;

    public ForgetReader(PageRepositoryPort pages, TieRepositoryPort ties) {
        this.pages = pages;
        this.ties = ties;
    }

    @Override
    public void left(CampaignId campaign, AccountId account) {
        pages.forget(campaign, account);
        ties.forget(campaign, account);
    }
}
