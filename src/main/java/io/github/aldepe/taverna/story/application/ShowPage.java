package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.story.application.Curtain.Audience;
import io.github.aldepe.taverna.story.domain.PageId;
import java.util.Optional;
import java.util.Set;

/**
 * Lets the players know that a page exists: how it is called for them, and its picture. What is inside stays closed. It
 * can also be taken back.
 */
@UseCase
public class ShowPage {

    private final Scribe scribe;
    private final Curtain curtain;

    ShowPage(Scribe scribe, Curtain curtain) {
        this.scribe = scribe;
        this.curtain = curtain;
    }

    /** From now on, exactly these players know it. */
    public void execute(CampaignId campaign, AccountId who, PageId id, boolean everybody, Set<AccountId> some) {
        var stage = scribe.turnOfDm(campaign, who);
        var page = scribe.page(campaign, id);
        var readers = curtain.readers(campaign, new Audience(everybody, some));
        if (!everybody && stage.scene().filter(id::equals).isPresent()) {
            // Everybody was looking at it.
            scribe.changeStage(stage, it -> it.showing(Optional.empty()));
        }
        scribe.change(
                campaign, scribe.withTheOnesThatPointAt(campaign, id), () -> curtain.showExactlyTo(page, readers));
    }
}
