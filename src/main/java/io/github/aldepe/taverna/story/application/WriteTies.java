package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.archive.Trash;
import io.github.aldepe.taverna.archive.Trash.Discard;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Deletable;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.shared.Viewer;
import io.github.aldepe.taverna.story.application.Curtain.Audience;
import io.github.aldepe.taverna.story.domain.Readers;
import io.github.aldepe.taverna.story.domain.StoryEvent.TieChanged;
import io.github.aldepe.taverna.story.domain.StoryProblem;
import io.github.aldepe.taverna.story.domain.Tie;
import io.github.aldepe.taverna.story.domain.TieEnd;
import io.github.aldepe.taverna.story.domain.TieId;
import io.github.aldepe.taverna.story.domain.TieKind;
import io.github.aldepe.taverna.tabletop.Figures;
import io.github.aldepe.taverna.tabletop.Figures.Figure;
import java.util.Optional;
import java.util.Set;

/** What two things have to do with each other. The DM writes about everything, and each player about their character. */
@UseCase
public class WriteTies {

    static final int MAX_TIES = 1000;

    private final Scribe scribe;
    private final Curtain curtain;
    private final PageRepositoryPort pages;
    private final StageRepositoryPort stages;
    private final TieRepositoryPort ties;
    private final Figures figures;
    private final StoryEventsPort events;
    private final Trash trash;

    WriteTies(
            Scribe scribe,
            Curtain curtain,
            PageRepositoryPort pages,
            StageRepositoryPort stages,
            TieRepositoryPort ties,
            Figures figures,
            StoryEventsPort events,
            Trash trash) {
        this.scribe = scribe;
        this.curtain = curtain;
        this.pages = pages;
        this.stages = stages;
        this.ties = ties;
        this.figures = figures;
        this.events = events;
        this.trash = trash;
    }

    /** A player says whether everybody sees it or only the DM. The DM can also choose which of the players do. */
    public record Writing(TieKind kind, String words, String back, boolean everybody, Set<AccountId> some) {}

    /** Between two things that this person knows. Sending it twice adds only one. */
    public void add(CampaignId campaign, AccountId who, TieId id, TieEnd from, TieEnd to, Writing what) {
        var viewer = turnOf(campaign, who);
        if (ties.find(campaign, id).isPresent()) {
            return;
        }
        // Both of them, because each one refuses what is not there.
        var isTheirs = isTheirs(campaign, viewer, from) | isTheirs(campaign, viewer, to);
        if (!viewer.dm() && !isTheirs) {
            throw new RefusedException(StoryProblem.NOT_YOUR_TIE);
        }
        if (ties.count(campaign, who) >= MAX_TIES) {
            throw new RefusedException(StoryProblem.TOO_MANY_TIES);
        }
        var readers = readers(campaign, viewer, Readers.NOBODY, what);
        var tie = new Tie(id, campaign, from, to, what.kind(), what.words(), what.back(), Optional.of(who), readers, 0);
        ties.add(tie);
        tell(Optional.empty(), Optional.of(tie));
    }

    private boolean isTheirs(CampaignId campaign, Viewer viewer, TieEnd end) {
        end.aPage()
                .map(page -> scribe.page(campaign, page))
                .filter(page -> !page.visibleTo(viewer))
                .ifPresent(page -> {
                    throw new RefusedException(StoryProblem.PAGE_NOT_FOUND);
                });
        return end.aCharacter()
                .map(character -> figures.find(campaign, character)
                        .orElseThrow(() -> new RefusedException(StoryProblem.TIE_END_NOT_FOUND)))
                .flatMap(Figure::owner)
                .filter(viewer.account()::equals)
                .isPresent();
    }

    private Readers readers(CampaignId campaign, Viewer viewer, Readers before, Writing what) {
        if (viewer.dm()) {
            return before.changedTo(curtain.readers(campaign, new Audience(what.everybody(), what.some())));
        }
        if (what.everybody()) {
            return before.changedTo(Readers.everybody(scribe.now()));
        }
        // If the DM had shown it to some of the others, that is a matter of the DM.
        return before.everybody() ? Readers.NOBODY : before;
    }

    public void change(CampaignId campaign, AccountId who, TieId id, Writing what, int version) {
        var viewer = turnOf(campaign, who);
        var tie = tie(campaign, id, viewer);
        var changed = tie.changed(
                what.kind(), what.words(), what.back(), readers(campaign, viewer, tie.readers(), what), version);
        ties.save(changed);
        tell(Optional.of(tie), Optional.of(changed));
    }

    public void delete(CampaignId campaign, AccountId who, TieId id) {
        var tie = tie(campaign, id, turnOf(campaign, who));
        trash.keeping(Discard.of(campaign, who, Deletable.TIE, id.value(), tie.words()), () -> ties.delete(id));
        tell(Optional.of(tie), Optional.empty());
    }

    private Viewer turnOf(CampaignId campaign, AccountId who) {
        var viewer = scribe.member(campaign, who);
        stages.hold(campaign);
        return viewer;
    }

    /** One that this person can change. For the rest of the players it is there only if they can see it. */
    private Tie tie(CampaignId campaign, TieId id, Viewer viewer) {
        var tie = ties.find(campaign, id)
                .filter(it ->
                        it.seenBy(viewer, pages.readersOf(campaign, it.pages())).isPresent())
                .orElseThrow(() -> new RefusedException(StoryProblem.TIE_NOT_FOUND));
        if (!tie.obeys(viewer)) {
            throw new RefusedException(StoryProblem.NOT_YOUR_TIE);
        }
        return tie;
    }

    private void tell(Optional<Tie> before, Optional<Tie> after) {
        var any = after.or(() -> before).orElseThrow();
        events.publish(new TieChanged(before, after, pages.readersOf(any.campaign(), any.pages())));
    }
}
