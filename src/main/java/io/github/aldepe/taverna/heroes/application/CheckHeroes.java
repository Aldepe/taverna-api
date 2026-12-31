package io.github.aldepe.taverna.heroes.application;

import static io.github.aldepe.taverna.archive.CampaignReader.mustFit;

import io.github.aldepe.taverna.archive.CampaignReader;
import io.github.aldepe.taverna.heroes.domain.HeroProblem;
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
        var party = readHeroes.all(campaign, dm).heroes();
        mustFit(party.size(), WriteHero.MOST_OF_A_CAMPAIGN, HeroProblem.TOO_MANY_HEROES);
        requests.in(campaign);
    }
}
