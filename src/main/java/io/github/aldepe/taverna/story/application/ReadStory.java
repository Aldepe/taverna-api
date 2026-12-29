package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.story.domain.PieceKind;
import io.github.aldepe.taverna.story.domain.SeenStory;
import io.github.aldepe.taverna.story.domain.Story;
import java.util.Set;

/** The index of a story, with what is going on now. For a player, it is the one of their diary. */
@UseCase
public class ReadStory {

    private final Scribe scribe;
    private final PageRepositoryPort pages;
    private final PieceRepositoryPort pieces;
    private final StageRepositoryPort stages;

    ReadStory(Scribe scribe, PageRepositoryPort pages, PieceRepositoryPort pieces, StageRepositoryPort stages) {
        this.scribe = scribe;
        this.pages = pages;
        this.pieces = pieces;
        this.stages = stages;
    }

    public SeenStory execute(CampaignId campaign, AccountId who) {
        var viewer = scribe.member(campaign, who);
        var steps = pieces.in(campaign, Set.of(PieceKind.GOAL, PieceKind.TASK));
        return new Story(pages.in(campaign), steps, stages.read(campaign)).seenBy(viewer);
    }
}
