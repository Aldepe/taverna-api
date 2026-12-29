package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Texts;
import io.github.aldepe.taverna.shared.Viewer;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Somebody or something that plays: a character, a monster, a horse. It is the same one on every map of its campaign,
 * and on each of them a token stands for it. Without a way of its own, its health is shown as the table says. The
 * version changes with its look and its numbers, which are what two people could be editing at once.
 */
public record Creature(
        CreatureId id,
        CampaignId campaign,
        Look look,
        Optional<Health> health,
        Stats stats,
        List<State> states,
        String notes,
        Optional<HealthShown> shown,
        int version) {

    public static final int MAX_NOTES_LENGTH = 4000;

    public Creature {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(campaign, "campaign");
        Objects.requireNonNull(look, "look");
        Objects.requireNonNull(health, "health");
        Objects.requireNonNull(stats, "stats");
        Objects.requireNonNull(shown, "shown");
        states = List.copyOf(states);
        notes = Texts.paragraphs(notes, MAX_NOTES_LENGTH, TabletopProblem.NOTES_TOO_LONG);
        if (states.stream().map(State::condition).distinct().count() < states.size()) {
            throw new RefusedException(TabletopProblem.STATE_NOT_VALID);
        }
    }

    /** Somebody plays with it, so it stays in the campaign also when it is not on any map. */
    public boolean isCharacter() {
        return look.owner().isPresent();
    }

    public boolean belongsTo(AccountId account) {
        return look.owner().filter(account::equals).isPresent();
    }

    public boolean hasFallen() {
        return health.filter(Health::isGone).isPresent();
    }

    /** A monster without points has no more turns. A character does, to fight against death. */
    boolean canHaveATurn() {
        return isCharacter() || !hasFallen();
    }

    /** The equals roll their initiative together. */
    boolean isLike(Creature other) {
        return !isCharacter()
                && !other.isCharacter()
                && look.kind().equalsIgnoreCase(other.look().kind())
                && stats.initiativeBonus() == other.stats().initiativeBonus();
    }

    public Creature looking(Look newLook) {
        return new Creature(id, campaign, newLook, health, stats, states, notes, shown, version + 1);
    }

    /** Without a maximum, nobody counts its points. */
    public Creature withNumbers(Optional<Integer> maxHealth, Stats newStats) {
        var newHealth = maxHealth.map(max -> health.map(now -> now.upTo(max)).orElseGet(() -> Health.full(max)));
        return new Creature(id, campaign, look, newHealth, newStats, states, notes, shown, version + 1);
    }

    public Creature withNotes(String newNotes) {
        return new Creature(id, campaign, look, health, stats, states, newNotes, shown, version);
    }

    public Creature showingHealth(Optional<HealthShown> how) {
        return new Creature(id, campaign, look, health, stats, states, notes, how, version);
    }

    /** A creature is only once under each condition, so this takes the place of the one that there was. */
    public Creature under(State state) {
        var others = states.stream().filter(each -> each.condition() != state.condition());
        return withStates(Stream.concat(others, Stream.of(state)));
    }

    public Creature freeOf(Condition condition) {
        return withStates(states.stream().filter(each -> each.condition() != condition));
    }

    /** Its turn has ended, and with it the states that lasted until then. */
    public Creature afterItsTurn(int round) {
        return withStates(states.stream().filter(state -> !state.isOverAfter(round)));
    }

    /** Without rounds to count, what was going to last some of them ends now. */
    public Creature afterTheCombat() {
        return withStates(states.stream().filter(state -> state.lastRound().isEmpty()));
    }

    private Creature withStates(Stream<State> newStates) {
        return new Creature(id, campaign, look, health, stats, newStates.toList(), notes, shown, version);
    }

    private Creature withHealth(Health newHealth) {
        return new Creature(id, campaign, look, Optional.of(newHealth), stats, states, notes, shown, version);
    }

    /** How it ends up, and what that did to it. */
    public record Struck(Creature creature, Blow blow) {}

    public Struck struck(BlowId blow, BlowKind kind, int amount, AccountId by, Instant now) {
        var before = health.orElseThrow(() -> new RefusedException(TabletopProblem.WITHOUT_HEALTH));
        Blow.checkAmount(amount);
        var after = switch (kind) {
            case HURT -> before.hurt(amount);
            case HEAL -> before.healed(amount);
            case TEMPORARY -> before.protectedBy(amount);
        };
        var points = after.current() - before.current();
        var temporary = after.temporary() - before.temporary();
        return new Struck(
                withHealth(after), new Blow(blow, id, kind, amount, points, temporary, Optional.of(by), now, false));
    }

    /** As if that blow had not happened. What came after it stays. */
    public Creature without(Blow blow) {
        return health.map(now -> withHealth(now.without(blow))).orElse(this);
    }

    /** Whoever plays with it knows all its numbers, and the secrets are only for the DM. */
    public SeenCreature seenBy(Viewer viewer, HealthRules rules) {
        var knowsItAll = viewer.dm() || belongsTo(viewer.account());
        var secrets = Optional.of(new SeenCreature.Secrets(notes, shown)).filter(it -> viewer.dm());
        return new SeenCreature(
                id,
                look,
                health.flatMap(howItIsShownTo(viewer, rules)::of),
                hasFallen(),
                states,
                Optional.of(new SeenCreature.Sheet(version, stats, secrets)).filter(sheet -> knowsItAll));
    }

    HealthShown howItIsShownTo(Viewer viewer, HealthRules rules) {
        if (viewer.dm() || belongsTo(viewer.account())) {
            return HealthShown.NUMBERS;
        }
        return shown.orElse(isCharacter() ? rules.companions() : rules.enemies());
    }
}
