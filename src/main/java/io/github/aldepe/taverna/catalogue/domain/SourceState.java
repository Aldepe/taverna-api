package io.github.aldepe.taverna.catalogue.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/** When a source was asked for the last time, and how it went. The edition is the one of the last time that it worked. */
public record SourceState(
        SourceId source,
        String edition,
        SourceStatus state,
        Instant beganAt,
        Optional<Instant> endedAt,
        Optional<Instant> succeededAt,
        int added,
        Optional<SourceTrouble> trouble) {

    /** Between two of them, so that nobody bothers a server that is free for everybody. */
    private static final Duration PAUSE = Duration.ofMinutes(1);

    private static final Duration OLD = Duration.ofDays(7);
    private static final Duration ANOTHER_TRY = Duration.ofDays(1);

    public enum SourceStatus {
        RUNNING,
        DONE,
        FAILED
    }

    /** Why it did not work. */
    public enum SourceTrouble {
        /** There is no connection, or it does not answer. */
        UNREACHABLE,
        /** It has answered that it does not want to. */
        REFUSED,
        /** What it says is not what it used to be. */
        NOT_UNDERSTOOD,
        /** The application was closed in the middle. */
        INTERRUPTED
    }

    public SourceState {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(edition, "edition");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(beganAt, "beganAt");
        Objects.requireNonNull(endedAt, "endedAt");
        Objects.requireNonNull(succeededAt, "succeededAt");
        Objects.requireNonNull(trouble, "trouble");
    }

    public static SourceState beginning(SourceId source, Instant now) {
        return new SourceState(
                source, "", SourceStatus.RUNNING, now, Optional.empty(), Optional.empty(), 0, Optional.empty());
    }

    public SourceState again(Instant now) {
        return new SourceState(
                source, edition, SourceStatus.RUNNING, now, Optional.empty(), succeededAt, added, Optional.empty());
    }

    public SourceState done(Instant now, String newEdition, int newOnes) {
        return new SourceState(
                source,
                newEdition,
                SourceStatus.DONE,
                beganAt,
                Optional.of(now),
                Optional.of(now),
                newOnes,
                Optional.empty());
    }

    public SourceState failed(Instant now, SourceTrouble why) {
        return new SourceState(
                source, edition, SourceStatus.FAILED, beganAt, Optional.of(now), succeededAt, added, Optional.of(why));
    }

    public boolean isRunning() {
        return state == SourceStatus.RUNNING;
    }

    public boolean canBegin(Instant now) {
        return !isRunning() && (source.source().isAtHand() || !now.isBefore(beganAt.plus(PAUSE)));
    }

    /** It worked long ago. If it is failing, it is not asked all the time. */
    public boolean isOld(Instant now) {
        return succeededAt.map(last -> now.isAfter(last.plus(OLD))).orElse(true)
                && now.isAfter(beganAt.plus(ANOTHER_TRY));
    }
}
