package io.github.aldepe.taverna.copies.application;

import io.github.aldepe.taverna.copies.application.CopyMakerPort.CopyFailedException;
import io.github.aldepe.taverna.copies.domain.Copy;
import io.github.aldepe.taverna.copies.domain.CopyProblem;
import io.github.aldepe.taverna.copies.domain.CopyReason;
import io.github.aldepe.taverna.copies.domain.Keeping;
import io.github.aldepe.taverna.copies.domain.Occasion;
import io.github.aldepe.taverna.live.WhoIsHere;
import io.github.aldepe.taverna.shared.RefusedException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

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

    private final Optional<CopyMakerPort> maker;
    private final CopyShelfPort shelf;
    private final ContentMarkPort mark;
    private final WhoIsHere people;
    private final Clock clock;
    private final AtomicBoolean busy = new AtomicBoolean();

    private boolean someoneWasHere;
    private Optional<Instant> emptySince = Optional.empty();
    private volatile Optional<Setback> setback = Optional.empty();

    public CopyRounds(
            Optional<CopyMakerPort> maker, CopyShelfPort shelf, ContentMarkPort mark, WhoIsHere people, Clock clock) {
        this.maker = maker;
        this.shelf = shelf;
        this.mark = mark;
        this.people = people;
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
            inTurn(it -> {
                it.sendAway();
                return "";
            });
        }
    }

    /** Refuses when there is already one being made. */
    public void make(CopyReason reason, boolean quick) {
        var isDone = inTurn(it -> it.make(reason, quick));
        if (!isDone) {
            throw new RefusedException(CopyProblem.ALREADY_COPYING);
        }
        shelf.forget(Keeping.notWorthKeeping(shelf.all(), clock.instant(), ZoneId.systemDefault()));
    }

    @FunctionalInterface
    private interface Work {
        String on(CopyMakerPort maker) throws CopyFailedException;
    }

    /** Whether it was its turn, and not how it went. */
    private boolean inTurn(Work work) {
        var it = maker.orElseThrow(() -> new RefusedException(CopyProblem.COPIES_NOT_POSSIBLE));
        if (!busy.compareAndSet(false, true)) {
            return false;
        }
        try {
            var problem = work.on(it);
            setback = problem.isEmpty() ? Optional.empty() : Optional.of(because(Setback.Kind.NOT_AWAY, problem));
        } catch (CopyFailedException failure) {
            setback = Optional.of(because(Setback.Kind.NOT_MADE, failure.getMessage()));
        } finally {
            busy.set(false);
        }
        return true;
    }

    private Setback because(Setback.Kind kind, String why) {
        LOG.log(Level.WARNING, () -> "There is no copy where there should be one, " + kind + ": " + why);
        return new Setback(kind, why, clock.instant());
    }
}
