package io.github.aldepe.taverna.heroes.application;

import io.github.aldepe.taverna.archive.CampaignReader;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;

/** The sheets of a campaign that has come in a file, with all their numbers worked out. */
@UseCase
public class CheckHeroes implements CampaignReader {

    private final ReadHeroes readHeroes;
    private final RequestRepositoryPort requests;

    CheckHeroes(ReadHeroes readHeroes, RequestRepositoryPort requests) {
        this.readHeroes = readHeroes;
        this.requests = requests;
    }

    @Override
    public void readAll(CampaignId campaign, AccountId dm) {
        readHeroes.all(campaign, dm);
        requests.in(campaign);
    }
}
