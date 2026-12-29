package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Helper;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Viewer;
import io.github.aldepe.taverna.story.domain.OpenPage;
import io.github.aldepe.taverna.story.domain.Page;
import io.github.aldepe.taverna.story.domain.PageId;
import io.github.aldepe.taverna.story.domain.PageKind;
import io.github.aldepe.taverna.story.domain.Piece;
import io.github.aldepe.taverna.story.domain.Shown;
import io.github.aldepe.taverna.story.domain.Stage;
import io.github.aldepe.taverna.story.domain.StoryEvent.PageChanged;
import io.github.aldepe.taverna.story.domain.StoryEvent.StageChanged;
import io.github.aldepe.taverna.story.domain.StoryProblem;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

/**
 * Where every change of a story begins and ends: who is asking, whose turn it is, and how everybody finds out. It looks
 * at the pages before and after, so no use case has to think about what each player had seen.
 */
@Helper
final class Scribe {

    private final CampaignSeats seats;
    private final PageRepositoryPort pages;
    private final PieceRepositoryPort pieces;
    private final StageRepositoryPort stages;
    private final StoryEventsPort events;
    private final Clock clock;

    Scribe(
            CampaignSeats seats,
            PageRepositoryPort pages,
            PieceRepositoryPort pieces,
            StageRepositoryPort stages,
            StoryEventsPort events,
            Clock clock) {
        this.seats = seats;
        this.pages = pages;
        this.pieces = pieces;
        this.stages = stages;
        this.events = events;
        this.clock = clock;
    }

    Instant now() {
        return clock.instant();
    }

    Viewer member(CampaignId campaign, AccountId who) {
        return new Viewer(who, seats.asMember(campaign, who).dm());
    }

    /** Only the DM writes the story. In each campaign the changes wait for each other, so they have an order. */
    Stage turnOfDm(CampaignId campaign, AccountId who) {
        seats.asDm(campaign, who);
        return stages.hold(campaign);
    }

    Page page(CampaignId campaign, PageId id) {
        return pages.find(campaign, id).orElseThrow(() -> new RefusedException(StoryProblem.PAGE_NOT_FOUND));
    }

    OpenPage open(Page page) {
        var inside = pieces.of(page.id());
        var alike = pages.in(page.campaign(), page.kind());
        return new OpenPage(
                page,
                inside,
                page.kind() == PageKind.SESSION ? stages.guestsOf(page.id()) : Set.of(),
                alike,
                pages.readersOf(page.campaign(), pointedAtBy(alike, inside)));
    }

    private static Set<PageId> pointedAtBy(List<Page> alike, List<Piece> inside) {
        var others = new LinkedHashSet<PageId>();
        alike.forEach(page -> page.parent().ifPresent(others::add));
        for (var piece : inside) {
            piece.link().ifPresent(others::add);
            others.addAll(piece.content().text().mentions());
        }
        return others;
    }

    /** Does something and then tells each person what is new for them in these pages. */
    void change(CampaignId campaign, Collection<PageId> which, Runnable work) {
        var before = openAll(campaign, which);
        work.run();
        var after = openAll(campaign, which);
        for (var id : new LinkedHashSet<>(which)) {
            events.publish(new PageChanged(before.get(id), after.get(id)));
        }
    }

    void change(Page page, Runnable work) {
        change(page.campaign(), List.of(page.id()), work);
    }

    private LinkedHashMap<PageId, Optional<OpenPage>> openAll(CampaignId campaign, Collection<PageId> which) {
        var open = new LinkedHashMap<PageId, Optional<OpenPage>>();
        which.forEach(id ->
                open.computeIfAbsent(id, same -> pages.find(campaign, same).map(this::open)));
        return open;
    }

    /** This page and the ones where it is mentioned, because each person sees them according to what they know of it. */
    Set<PageId> withTheOnesThatPointAt(CampaignId campaign, PageId id) {
        var all = new LinkedHashSet<>(Set.of(id));
        pieces.pointingAt(campaign, id).forEach(piece -> all.add(piece.page()));
        return all;
    }

    void changeStage(Stage before, UnaryOperator<Stage> how) {
        var after = how.apply(before);
        if (!after.equals(before)) {
            stages.save(after);
            events.publish(new StageChanged(before, readersOf(before), after, readersOf(after)));
        }
    }

    Shown readersOf(Stage stage) {
        return pages.readersOf(
                stage.campaign(),
                Stream.concat(stage.scene().stream(), stage.session().stream()).toList());
    }
}
