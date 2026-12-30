package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.dice.Evening;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.Optional;

/** The dice want to know in which session they are rolled. */
@UseCase
public class TellTheEvening implements Evening {

    private final StageRepositoryPort stages;

    TellTheEvening(StageRepositoryPort stages) {
        this.stages = stages;
    }

    @Override
    public Optional<PageId> of(CampaignId campaign) {
        return stages.read(campaign).session();
    }
}
