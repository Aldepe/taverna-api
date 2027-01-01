package io.github.aldepe.taverna.copies.application;

import io.github.aldepe.taverna.archive.OldCampaigns;
import io.github.aldepe.taverna.archive.OldCampaigns.Brought;
import io.github.aldepe.taverna.copies.application.CopyMakerPort.CopyFailedException;
import io.github.aldepe.taverna.copies.domain.Copy;
import io.github.aldepe.taverna.copies.domain.Copy.CopiedCampaign;
import io.github.aldepe.taverna.copies.domain.CopyProblem;
import io.github.aldepe.taverna.copies.domain.CopyReason;
import io.github.aldepe.taverna.copies.domain.Keeping;
import io.github.aldepe.taverna.copies.domain.Occasion;
import io.github.aldepe.taverna.live.WhoIsHere;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Looks from time to time at whether it is time to make a copy, makes it and forgets the ones that are not worth keeping.
 * Only one at a time, whoever asks for it. It takes too long to be a transaction.
 */
public class CopyRounds {

    private static final Logger LOG = System.getLogger(CopyRounds.class.getName());
    private static final Duration AFTER_A_PROBLEM = Duration.ofHours(1);

    /** Without a copy for so long, something is wrong, even if nobody has said what. */
    private static final Duration TOO_LONG = Duration.ofHours(36);

    /** What went wrong the last time, and since when. */
    public record Setback(Kind kind, String why, Instant at) {

        public enum Kind {
            NOT_MADE,
            NOT_AWAY
        }
    }

    /** How it went the last time that somebody wanted only one campaign of a copy. Without what came back, why it did not. */
    public record Recovery(CopiedCampaign asked, Optional<Brought> brought, String why, Instant at) {}

    private final Optional<CopyMakerPort> maker;
    private final CopyShelfPort shelf;
    private final ContentMarkPort mark;
    private final WhoIsHere people;
    private final OldCampaigns campaigns;
    private final Clock clock;
    private final AtomicBoolean busy = new AtomicBoolean();

    private boolean someoneWasHere;
    private Optional<Instant> emptySince = Optional.empty();
    private volatile Optional<Setback> setback = Optional.empty();
    private volatile Optional<Recovery> recovery = Optional.empty();

    public CopyRounds(
            Optional<CopyMakerPort> maker,
            CopyShelfPort shelf,
            ContentMarkPort mark,
            WhoIsHere people,
            OldCampaigns campaigns,
            Clock clock) {
        this.maker = maker;
        this.shelf = shelf;
        this.mark = mark;
        this.people = people;
        this.campaigns = campaigns;
        this.clock = clock;
    }

    public boolean arePossible() {
        return maker.isPresent();
    }

    public boolean isBusy() {
        return busy.get();
    }

    public Optional<Setback> setback() {
        return setback;
    }

    public Optional<Recovery> recovery() {
        return recovery;
    }

    /** Whether there should be a copy that is not there. */
    public boolean isMissingOne() {
        if (maker.isEmpty()) {
            return false;
        }
        if (setback.isPresent()) {
            return true;
        }
        var last = shelf.all().stream().findFirst();
        return last.filter(
                        copy -> Duration.between(copy.madeAt(), clock.instant()).compareTo(TOO_LONG) > 0
                                && !copy.mark().equals(mark.read()))
                .isPresent();
    }

    /** Every few minutes, from only one thread. */
    public void look() {
        if (maker.isEmpty()) {
            return;
        }
        var now = clock.instant();
        var someoneIsHere = !people.everywhere().isEmpty();
        if (someoneIsHere) {
            emptySince = Optional.empty();
        } else if (someoneWasHere) {
            emptySince = Optional.of(now);
        }
        someoneWasHere = someoneIsHere;
        if (setback.filter(it -> Duration.between(it.at(), now).compareTo(AFTER_A_PROBLEM) < 0)
                .isPresent()) {
            return;
        }
        var last = shelf.all().stream().findFirst();
        Occasion.now(last, mark.read(), someoneIsHere, emptySince, now)
                .ifPresentOrElse(reason -> make(reason, someoneIsHere), () -> sendWhatIsMissing(last));
    }

    private void sendWhatIsMissing(Optional<Copy> last) {
        if (shelf.otherPlace().isPresent() && last.filter(copy -> !copy.away()).isPresent()) {
            inTurn(maker -> copying(() -> {
                maker.sendAway();
                return "";
            }));
        }
    }

    /** Refuses when there is already one being made. */
    public void make(CopyReason reason, boolean quick) {
        var isDone = inTurn(maker -> copying(() -> maker.make(reason, quick)));
        if (!isDone) {
            throw new RefusedException(CopyProblem.ALREADY_COPYING);
        }
        shelf.forget(Keeping.notWorthKeeping(shelf.all(), clock.instant(), ZoneId.systemDefault()));
    }

    /** Brings back only one campaign as it was then, as a new one. Nothing else changes. */
    public void recover(String copy, CampaignId campaign, AccountId keeper) {
        var asked = find(copy, campaign);
        recovery = Optional.empty();
        var isDone = inTurn(maker -> recovery = Optional.of(recover(maker, copy, asked, keeper)));
        if (!isDone) {
            throw new RefusedException(CopyProblem.ALREADY_COPYING);
        }
    }

    CopiedCampaign find(String copy, CampaignId campaign) {
        return shelf.all().stream()
                .filter(it -> it.id().equals(copy))
                .flatMap(it -> it.campaigns().stream())
                .filter(it -> it.id().equals(campaign))
                .findFirst()
                .orElseThrow(() -> new RefusedException(CopyProblem.COPY_NOT_FOUND));
    }

    private Recovery recover(CopyMakerPort maker, String copy, CopiedCampaign asked, AccountId keeper) {
        try {
            var brought = maker.open(copy, open -> campaigns.bring(open.database(), open.images(), asked.id(), keeper));
            return new Recovery(asked, Optional.of(brought), "", clock.instant());
        } catch (CopyFailedException | RefusedException failure) {
            LOG.log(
                    Level.WARNING,
                    () -> "The campaign " + asked.id() + " could not be recovered from " + copy,
                    failure);
            return new Recovery(asked, Optional.empty(), failure.getMessage(), clock.instant());
        }
    }

    /** Whether it was its turn, and not how it went. */
    private boolean inTurn(Consumer<CopyMakerPort> work) {
        var it = maker.orElseThrow(() -> new RefusedException(CopyProblem.COPIES_NOT_POSSIBLE));
        if (!busy.compareAndSet(false, true)) {
            return false;
        }
        try {
            work.accept(it);
        } finally {
            busy.set(false);
        }
        return true;
    }

    /** What did not go as it should, or nothing. */
    @FunctionalInterface
    private interface Copying {
        String run() throws CopyFailedException;
    }

    private void copying(Copying work) {
        try {
            var problem = work.run();
            setback = problem.isEmpty() ? Optional.empty() : Optional.of(because(Setback.Kind.NOT_AWAY, problem));
        } catch (CopyFailedException failure) {
            setback = Optional.of(because(Setback.Kind.NOT_MADE, failure.getMessage()));
        }
    }

    private Setback because(Setback.Kind kind, String why) {
        LOG.log(Level.WARNING, () -> "There is no copy where there should be one, " + kind + ": " + why);
        return new Setback(kind, why, clock.instant());
    }
}
