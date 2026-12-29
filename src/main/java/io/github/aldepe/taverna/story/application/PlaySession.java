package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.campaigns.Seat;
import io.github.aldepe.taverna.live.Arrivals;
import io.github.aldepe.taverna.live.Listeners;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.story.application.Curtain.Audience;
import io.github.aldepe.taverna.story.domain.Page;
import io.github.aldepe.taverna.story.domain.PageId;
import io.github.aldepe.taverna.story.domain.PageKind;
import io.github.aldepe.taverna.story.domain.PageStatus;
import io.github.aldepe.taverna.story.domain.Stage;
import io.github.aldepe.taverna.story.domain.StoryProblem;
import java.util.Optional;

/** An evening of play. While it is open, whoever comes is written down in it, and so are the scenes. */
@UseCase
public class PlaySession implements Arrivals {

    private final Scribe scribe;
    private final Curtain curtain;
    private final CampaignSeats seats;
    private final PageRepositoryPort pages;
    private final StageRepositoryPort stages;
    private final Listeners listeners;

    PlaySession(
            Scribe scribe,
            Curtain curtain,
            CampaignSeats seats,
            PageRepositoryPort pages,
            StageRepositoryPort stages,
            Listeners listeners) {
        this.scribe = scribe;
        this.curtain = curtain;
        this.seats = seats;
        this.pages = pages;
        this.stages = stages;
        this.listeners = listeners;
    }

    /** From here on it is in the diary of the players, with the scenes that they see and without the plan. */
    public void begin(CampaignId campaign, AccountId who, PageId id) {
        var stage = scribe.turnOfDm(campaign, who);
        var page = scribe.page(campaign, id);
        if (page.kind() != PageKind.SESSION) {
            throw new RefusedException(StoryProblem.NOT_A_SESSION);
        }
        var everybody = curtain.readers(campaign, Audience.EVERYBODY);
        var here = listeners.here(campaign);
        scribe.change(page, () -> {
            curtain.showAlsoTo(page, everybody);
            seats.in(campaign).stream()
                    .filter(seat -> !seat.dm() && here.contains(seat.account()))
                    .map(Seat::account)
                    .forEach(guest -> stages.welcome(id, guest));
        });
        scribe.changeStage(stage, it -> it.playing(Optional.of(id)));
    }

    /** The screen goes back to the map too. */
    public void end(CampaignId campaign, AccountId who) {
        var stage = scribe.turnOfDm(campaign, who);
        stage.session()
                .map(id -> scribe.page(campaign, id))
                .ifPresent(page -> scribe.change(
                        page, () -> pages.save(page.covered(page.cover().with(PageStatus.DONE)))));
        scribe.changeStage(stage, it -> Stage.empty(campaign));
    }

    @Override
    public void arrived(CampaignId campaign, AccountId account) {
        if (stages.read(campaign).session().isEmpty()) {
            return;
        }
        var player = !seats.asMember(campaign, account).dm();
        stages.hold(campaign)
                .session()
                .filter(id -> player && !stages.guestsOf(id).contains(account))
                .map(id -> scribe.page(campaign, id))
                .ifPresent((Page page) -> scribe.change(page, () -> stages.welcome(page.id(), account)));
    }
}
