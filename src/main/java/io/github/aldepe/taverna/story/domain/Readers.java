package io.github.aldepe.taverna.story.domain;

import io.github.aldepe.taverna.shared.AccountId;
import java.time.Instant;
import java.util.HashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Who has been shown something: everybody, some of the players or nobody. Whoever comes to the campaign later is part of
 * everybody. It remembers since when, to know what has been the last thing.
 */
public record Readers(boolean everybody, Set<AccountId> some, Optional<Instant> since) {

    public static final Readers NOBODY = new Readers(false, Set.of(), Optional.empty());

    public Readers {
        some = everybody ? Set.of() : Set.copyOf(some);
        Objects.requireNonNull(since, "since");
        since = everybody || !some.isEmpty() ? since : Optional.empty();
    }

    public static Readers everybody(Instant now) {
        return new Readers(true, Set.of(), Optional.of(now));
    }

    public static Readers only(Set<AccountId> some, Instant now) {
        return new Readers(false, some, Optional.of(now));
    }

    public boolean include(AccountId account) {
        return everybody || some.contains(account);
    }

    /** The ones that there were and the new ones. If that changes nothing, it keeps its moment. */
    public Readers and(Readers more) {
        if (everybody || some.containsAll(more.some) && !more.everybody) {
            return this;
        }
        var all = new HashSet<>(some);
        all.addAll(more.some);
        return new Readers(more.everybody, all, more.since);
    }

    /** Exactly these ones now. Its moment only changes when somebody new gets to know it. */
    public Readers changedTo(Readers others) {
        var somebodyNew = !everybody && (others.everybody || !some.containsAll(others.some));
        return new Readers(others.everybody, others.some, somebodyNew ? others.since : since);
    }
}
