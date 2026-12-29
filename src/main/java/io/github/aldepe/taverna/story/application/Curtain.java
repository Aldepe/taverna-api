package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.campaigns.Seat;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Helper;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.story.domain.Page;
import io.github.aldepe.taverna.story.domain.PieceKind;
import io.github.aldepe.taverna.story.domain.Readers;
import io.github.aldepe.taverna.story.domain.StoryProblem;
import java.time.Clock;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/** Shows the pages to somebody and takes them back. A document goes with everything that is written in it. */
@Helper
final class Curtain {

    private static final Set<PieceKind> WHAT_IS_WRITTEN = EnumSet.of(PieceKind.TEXT, PieceKind.PICTURE);

    private final CampaignSeats seats;
    private final PageRepositoryPort pages;
    private final PieceRepositoryPort pieces;
    private final Clock clock;

    Curtain(CampaignSeats seats, PageRepositoryPort pages, PieceRepositoryPort pieces, Clock clock) {
        this.seats = seats;
        this.pages = pages;
        this.pieces = pieces;
        this.clock = clock;
    }

    /** Who somebody wants to show something to, from now on. */
    record Audience(boolean everybody, Set<AccountId> some) {

        static final Audience EVERYBODY = new Audience(true, Set.of());
    }

    Readers readers(CampaignId campaign, Audience audience) {
        var players = seats.in(campaign).stream()
                .filter(seat -> !seat.dm())
                .map(Seat::account)
                .collect(Collectors.toSet());
        if (!players.containsAll(audience.some())) {
            throw new RefusedException(StoryProblem.READER_NOT_FOUND);
        }
        return new Readers(audience.everybody(), audience.some(), Optional.of(clock.instant()));
    }

    void showExactlyTo(Page page, Readers readers) {
        show(page, before -> before.changedTo(readers));
    }

    /** Whoever already knew it still does. */
    void showAlsoTo(Page page, Readers readers) {
        show(page, before -> before.and(readers));
    }

    private void show(Page page, UnaryOperator<Readers> how) {
        pages.save(page.shownTo(how.apply(page.readers())));
        if (page.kind().isShownWhole()) {
            pieces.of(page.id()).stream()
                    .filter(piece -> WHAT_IS_WRITTEN.contains(piece.kind()))
                    .forEach(piece -> pieces.save(piece.shownTo(how.apply(piece.readers()))));
        }
    }

    /** Who can read something new in this page from the beginning. */
    static Readers fromTheBeginning(Page page, PieceKind kind) {
        return page.kind().isShownWhole() && WHAT_IS_WRITTEN.contains(kind) ? page.readers() : Readers.NOBODY;
    }
}
