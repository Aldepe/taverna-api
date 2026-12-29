package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.MapShown;
import java.util.Optional;

/** When the DM puts a map on the table, the scene that was in front of it goes away. */
@UseCase
public class LeaveTheStage implements MapShown {

    private final Scribe scribe;
    private final StageRepositoryPort stages;

    LeaveTheStage(Scribe scribe, StageRepositoryPort stages) {
        this.scribe = scribe;
        this.stages = stages;
    }

    @Override
    public void shown(CampaignId campaign) {
        scribe.changeStage(stages.hold(campaign), it -> it.showing(Optional.empty()));
    }
}
