package io.github.aldepe.taverna.archive.application;

import io.github.aldepe.taverna.archive.domain.ArchiveProblem;
import io.github.aldepe.taverna.archive.domain.Discarded;
import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.identity.AccountDirectory;
import io.github.aldepe.taverna.images.ImageFiles;
import io.github.aldepe.taverna.live.Announcements;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Deletable;
import io.github.aldepe.taverna.shared.Logbook;
import io.github.aldepe.taverna.shared.Logbook.Happening;
import io.github.aldepe.taverna.shared.Logbook.Line;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/** What is in the trash: looking at it, bringing something back and emptying it. */
@UseCase
public class OpenTrash {

    private final TrashRepositoryPort trash;
    private final TrashRowsPort rows;
    private final CampaignSeats seats;
    private final AccountDirectory accounts;
    private final ImageFiles images;
    private final Announcements announcements;
    private final Clock clock;
    private final Logbook logbook;

    public OpenTrash(
            TrashRepositoryPort trash,
            TrashRowsPort rows,
            CampaignSeats seats,
            AccountDirectory accounts,
            ImageFiles images,
            Announcements announcements,
            Clock clock,
            Logbook logbook) {
        this.trash = trash;
        this.rows = rows;
        this.seats = seats;
        this.accounts = accounts;
        this.images = images;
        this.announcements = announcements;
        this.clock = clock;
        this.logbook = logbook;
    }

    /** With the names of whoever deleted each thing. */
    public record Found(List<Discarded> things, Map<AccountId, String> names) {}

    /** The DM sees everything that has been deleted in the campaign, and what they had in all of theirs. */
    public Found in(CampaignId campaign, AccountId who) {
        var seat = seats.asMember(campaign, who);
        var things = Stream.concat(
                        trash.in(campaign).stream(),
                        seat.dm()
                                ? trash.of(who).stream().filter(it -> it.kind() != Deletable.CAMPAIGN)
                                : Stream.empty())
                .filter(it -> it.obeys(who, seat.dm()))
                .toList();
        return named(things);
    }

    /** The campaigns that this person has deleted. */
    public Found campaigns(AccountId who) {
        return named(trash.of(who).stream()
                .filter(it -> it.kind() == Deletable.CAMPAIGN)
                .toList());
    }

    private Found named(List<Discarded> things) {
        var people = things.stream().flatMap(it -> it.by().stream()).distinct().toList();
        return new Found(things, accounts.namesOf(people));
    }

    /** It is where it was, as it was. Whoever has the campaign open sees it at once. */
    public void bringBack(AccountId who, UUID id) {
        var what = hold(who, id);
        rows.putBack(what.kind(), what.id(), trash.parcelOf(id));
        trash.delete(id);
        what.campaign().ifPresent(announcements::lookAgain);
        write(Happening.BROUGHT_BACK, what, who);
    }

    private void write(Happening happening, Discarded what, AccountId who) {
        logbook.write(new Line(happening, Optional.of(who), what.campaign(), Optional.of(what.kind()), what.name()));
    }

    /** Now for good. */
    public void empty(AccountId who, UUID id) {
        var what = hold(who, id);
        forget(what);
        write(Happening.DELETED_FOR_GOOD, what, who);
    }

    /** What has been there for too long. */
    public void forgetTheOldOnes() {
        trash.before(clock.instant().minus(Discarded.KEPT)).forEach(this::forget);
    }

    private void forget(Discarded what) {
        if (what.kind() == Deletable.CAMPAIGN) {
            images.forgetAllOf(new CampaignId(what.id()));
        } else {
            images.forget(rows.imagesIn(trash.parcelOf(what.id())));
        }
        trash.delete(what.id());
    }

    private Discarded hold(AccountId who, UUID id) {
        return trash.hold(id)
                .filter(it -> it.obeys(who, isDm(it, who)))
                .orElseThrow(() -> new RefusedException(ArchiveProblem.NOT_IN_THE_TRASH));
    }

    private boolean isDm(Discarded what, AccountId who) {
        return what.campaign().stream()
                .flatMap(campaign -> seats.in(campaign).stream())
                .anyMatch(seat -> seat.dm() && seat.account().equals(who));
    }
}
