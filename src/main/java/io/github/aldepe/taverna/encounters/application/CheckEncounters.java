package io.github.aldepe.taverna.encounters.application;

import io.github.aldepe.taverna.archive.CampaignReader;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;

/** What the DM had prepared in a campaign that has come in a file. */
@UseCase
public class CheckEncounters implements CampaignReader {

    private final EncounterRepositoryPort encounters;

    CheckEncounters(EncounterRepositoryPort encounters) {
        this.encounters = encounters;
    }

    @Override
    public void readAll(CampaignId campaign, AccountId dm) {
        encounters.in(campaign);
    }
}
