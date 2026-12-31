package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Texts;
import io.github.aldepe.taverna.shared.Viewer;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.IntSupplier;
import java.util.stream.Stream;

/**
 * Somebody or something that plays: a character, a monster, a horse. It is the same one on every map of its campaign,
 * and on each of them a token stands for it. Without a way of its own, its health is shown as the table says. The
 * version changes with its look and its numbers, which are what two people could be editing at once. With a sheet, its
 * numbers come from there.
 */
public record Creature(
        CreatureId id,
        CampaignId campaign,
        Look look,
        Optional<Health> health,
        Stats stats,
        List<State> states,
        Optional<Light> light,
        String notes,
        Optional<HealthShown> shown,
        Optional<Nature> nature,
        Bond bond,
        int version) {

    public static final int MAX_NOTES_LENGTH = 4000;

    public Creature {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(campaign, "campaign");
        Objects.requireNonNull(look, "look");
        Objects.requireNonNull(health, "health");
        Objects.requireNonNull(stats, "stats");
        Objects.requireNonNull(light, "light");
        Objects.requireNonNull(shown, "shown");
        Objects.requireNonNull(nature, "nature");
        Objects.requireNonNull(bond, "bond");
        states = List.copyOf(states);
        notes = Texts.paragraphs(notes, MAX_NOTES_LENGTH, TabletopProblem.NOTES_TOO_LONG);
        if (states.stream().map(State::condition).distinct().count() < states.size()) {
            throw new RefusedException(TabletopProblem.STATE_NOT_VALID);
        }
    }

    /** Without anything behind it: a character, or something that the DM has made up. */
    public Creature(
            CreatureId id,
            CampaignId campaign,
            Look look,
            Optional<Health> health,
            Stats stats,
            List<State> states,
            String notes,
            Optional<HealthShown> shown,
            int version) {
        this(
                id,
                campaign,
                look,
                health,
                stats,
                states,
                Optional.empty(),
                notes,
                shown,
                Optional.empty(),
                Bond.NONE,
                version);
    }

    /** Somebody plays with it, or something ties it to the campaign, so it stays also when it is not on any map. */
    public boolean isCharacter() {
        return bond != Bond.NONE || look.owner().isPresent();
    }

    /** The table does not decide its numbers. */
    public boolean hasSheet() {
        return bond == Bond.SHEET;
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
        return new Creature(
                id, campaign, newLook, health, stats, states, light, notes, shown, nature, bond, version + 1);
    }

    /** Without a maximum, nobody counts its points. */
    public Creature withNumbers(Optional<Integer> maxHealth, Stats newStats) {
        var newHealth = maxHealth.map(max -> health.map(now -> now.upTo(max)).orElseGet(() -> Health.full(max)));
        return new Creature(
                id, campaign, look, newHealth, newStats, states, light, notes, shown, nature, bond, version + 1);
    }

    /** The table does not decide any more what its numbers are. */
    public Creature outOfItsSheet(Look newLook, int maxHealth, Stats newStats) {
        var newHealth = health.map(now -> now.grownTo(maxHealth)).orElseGet(() -> Health.full(maxHealth));
        var isTheSame = newLook.equals(look)
                && newStats.equals(stats)
                && health.filter(newHealth::equals).isPresent()
                && hasSheet();
        return isTheSame
                ? this
                : new Creature(
                        id,
                        campaign,
                        newLook,
                        Optional.of(newHealth),
                        newStats,
                        states,
                        light,
                        notes,
                        shown,
                        nature,
                        Bond.SHEET,
                        version + 1);
    }

    /** After a long rest. Whoever was exhausted is a bit less. */
    public Creature rested() {
        var newStates = states.stream().flatMap(state -> state.afterALongRest().stream());
        var well = withStates(newStates);
        return health.map(now -> well.withHealth(Health.full(now.max()))).orElse(well);
    }

    public Creature healed(int points) {
        return health.map(now -> withHealth(now.healed(points))).orElse(this);
    }

    /** Only when it is better than what they had. */
    public Creature protectedBy(int points) {
        return health.filter(now -> now.temporary() < points)
                .map(now -> withHealth(now.protectedBy(points)))
                .orElse(this);
    }

    public int exhaustion() {
        return states.stream()
                .filter(state -> state.condition() == Condition.EXHAUSTION)
                .mapToInt(State::level)
                .findFirst()
                .orElse(0);
    }

    /** Without one, only its own eyes help it in the dark. */
    public Creature carrying(Optional<Light> newLight) {
        return new Creature(id, campaign, look, health, stats, states, newLight, notes, shown, nature, bond, version);
    }

    /** How far it sees when it is dark, in metres. */
    public double sightInTheDark() {
        return Math.max(stats.darkvision(), light.map(Light::metres).orElse(0.0));
    }

    public Creature withNotes(String newNotes) {
        return new Creature(id, campaign, look, health, stats, states, light, newNotes, shown, nature, bond, version);
    }

    public Creature showingHealth(Optional<HealthShown> how) {
        return new Creature(id, campaign, look, health, stats, states, light, notes, how, nature, bond, version);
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

    /** Some of what it had already used comes back, and for some of it a die decides. */
    public Creature beginningItsTurn(IntSupplier die) {
        return withNature(nature.map(it -> it.whenItsTurnBegins(die)));
    }

    /** How many times it has done one of the things that it can only do a few times. */
    public Creature using(int power, int times) {
        var known = nature.orElseThrow(() -> new RefusedException(TabletopProblem.POWER_NOT_VALID));
        return withNature(Optional.of(known.using(power, times)));
    }

    private Creature withNature(Optional<Nature> newNature) {
        return new Creature(id, campaign, look, health, stats, states, light, notes, shown, newNature, bond, version);
    }

    /** Without rounds to count, what was going to last some of them ends now. */
    public Creature afterTheCombat() {
        return withStates(states.stream().filter(state -> state.lastRound().isEmpty()));
    }

    private Creature withStates(Stream<State> newStates) {
        return new Creature(
                id, campaign, look, health, stats, newStates.toList(), light, notes, shown, nature, bond, version);
    }

    private Creature withHealth(Health newHealth) {
        return new Creature(
                id, campaign, look, Optional.of(newHealth), stats, states, light, notes, shown, nature, bond, version);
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
        var secrets =
                Optional.of(new SeenCreature.Secrets(notes, shown, nature)).filter(it -> viewer.dm());
        return new SeenCreature(
                id,
                look,
                health.flatMap(howItIsShownTo(viewer, rules)::of),
                hasFallen(),
                hasSheet(),
                states,
                light,
                Optional.of(new SeenCreature.Sheet(version, stats, secrets)).filter(sheet -> knowsItAll));
    }

    HealthShown howItIsShownTo(Viewer viewer, HealthRules rules) {
        if (viewer.dm() || belongsTo(viewer.account())) {
            return HealthShown.NUMBERS;
        }
        return shown.orElse(isCharacter() ? rules.companions() : rules.enemies());
    }
}
