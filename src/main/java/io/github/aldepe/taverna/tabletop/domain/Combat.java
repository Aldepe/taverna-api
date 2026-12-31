package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.shared.Viewer;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.IntSupplier;
import java.util.stream.IntStream;

/**
 * Who is fighting on a map, in the order in which they play. The ones who have not written their initiative yet are at
 * the end. Before the first turn, the round is 0.
 *
 * <p>It remembers the last turns: the one of now is at the end, and behind it are the secret ones that led to it, up to
 * the last one that everybody saw. The players go on seeing that one until there is another that they can see.
 */
public record Combat(MapId map, List<Fighter> fighters, List<Turn> turns) {

    public static final int MAX_FIGHTERS = 100;
    public static final int MAX_ROUNDS_OF_A_STATE = 100;

    private static final int MAX_INITIATIVE = 99;

    /** In secret, because some of the players did not see whoever had it. */
    public record Turn(TokenId who, int round, boolean secret) {

        public Turn {
            Objects.requireNonNull(who, "who");
        }

        private boolean isASecretOf(TokenId id) {
            return secret && who.equals(id);
        }
    }

    public Combat {
        Objects.requireNonNull(map, "map");
        fighters = List.copyOf(fighters);
        turns = List.copyOf(turns);
        if (fighters.size() > MAX_FIGHTERS) {
            throw new RefusedException(TabletopProblem.TOO_MANY_THINGS);
        }
    }

    public static Combat on(MapId map) {
        return new Combat(map, List.of(), List.of());
    }

    public int round() {
        return turns.isEmpty() ? 0 : turns.getLast().round();
    }

    /** Nobody before the first turn, and also when the last one who could have a turn has gone away. */
    public Optional<Fighter> playing() {
        return turns.isEmpty() ? Optional.empty() : fighter(turns.getLast().who());
    }

    public Optional<Fighter> fighter(TokenId id) {
        return fighters.stream().filter(each -> each.is(id)).findFirst();
    }

    /** Whether the turn of now is this one. Nobody can have it. */
    public boolean isTheTurnOf(Optional<TokenId> who, int round) {
        return round == round()
                && playing().map(fighter -> fighter.token().id()).equals(who);
    }

    /**
     * The monsters roll at once, and the ones that are like another roll with it. Whoever has a player waits for them.
     * Whoever was already here stays as they are.
     */
    public Combat joinedBy(List<Token> tokens, IntSupplier die) {
        var combat = this;
        for (var token : tokens) {
            if (combat.fighter(token.id()).isPresent()) {
                continue;
            }
            combat = combat.inOrder(new Fighter(token, combat.initiativeAtTheDoor(token.creature(), die)));
        }
        return combat;
    }

    private Optional<Integer> initiativeAtTheDoor(Creature creature, IntSupplier die) {
        if (creature.look().owner().isPresent()) {
            return Optional.empty();
        }
        return fighters.stream()
                .filter(each -> each.token().creature().isLike(creature))
                .findFirst()
                .flatMap(Fighter::initiative)
                .or(() -> Optional.of(die.getAsInt() + creature.stats().initiativeBonus()));
    }

    /** If it was playing, the turn is for the next one. */
    public Combat without(TokenId id) {
        var after = playing().filter(fighter -> fighter.is(id)).isPresent() ? passed() : this;
        return new Combat(map, after.others(id), after.turns);
    }

    public Combat withInitiative(TokenId id, int value) {
        if (value < -MAX_INITIATIVE || value > MAX_INITIATIVE) {
            throw new RefusedException(TabletopProblem.INITIATIVE_NOT_VALID);
        }
        var fighter = mustHave(id);
        if (fighter.initiative().filter(before -> before == value).isPresent()) {
            return this;
        }
        return new Combat(map, others(id), turns).inOrder(new Fighter(fighter.token(), Optional.of(value)));
    }

    /** Only among those who tie. */
    public Combat playingBefore(TokenId id, TokenId other) {
        var fighter = mustHave(id);
        if (id.equals(other) || !fighter.tiesWith(mustHave(other))) {
            throw new RefusedException(TabletopProblem.NOT_A_TIE);
        }
        var order = new ArrayList<>(others(id));
        order.add(placeOf(other, order), fighter);
        return new Combat(map, order, turns);
    }

    /** The turn is for the next one who can have it. After the last one, another round begins. */
    public Combat passed() {
        var from = turns.isEmpty() ? -1 : placeOf(turns.getLast().who(), fighters);
        for (var next = from + 1; next <= from + fighters.size(); next++) {
            var fighter = fighters.get(next % fighters.size());
            if (fighter.canHaveATurn()) {
                return withTheTurnOf(fighter, Math.max(1, round()) + next / fighters.size());
            }
        }
        return this;
    }

    /** For when somebody has gone too fast. Before the first turn there is nothing. */
    public Combat wentBack() {
        var from = turns.isEmpty() ? -1 : placeOf(turns.getLast().who(), fighters);
        for (var place = from - 1; place >= from - fighters.size(); place--) {
            var round = place < 0 ? round() - 1 : round();
            var fighter = fighters.get(Math.floorMod(place, fighters.size()));
            if (round > 0 && fighter.canHaveATurn()) {
                return withTheTurnOf(fighter, round);
            }
        }
        return this;
    }

    private Combat withTheTurnOf(Fighter fighter, int round) {
        var id = fighter.token().id();
        var turn = new Turn(id, round, fighter.token().isSecret());
        return new Combat(map, fighters, turn.secret() ? after(turn) : List.of(turn));
    }

    private List<Turn> after(Turn secret) {
        var trail = new ArrayList<>(turns);
        trail.removeIf(turn -> turn.isASecretOf(secret.who()));
        trail.add(secret);
        return trail;
    }

    /**
     * A state goes on until this creature has ended as many turns as that, and says so with the round of the last one.
     * If it is playing now, this turn does not count.
     */
    public int lastRoundOfAState(TokenId id, int rounds) {
        if (rounds < 1 || rounds > MAX_ROUNDS_OF_A_STATE) {
            throw new RefusedException(TabletopProblem.STATE_NOT_VALID);
        }
        var place = placeOf(mustHave(id).token().id(), fighters);
        var stillHasToPlay =
                playing().isPresent() && place > placeOf(turns.getLast().who(), fighters);
        return round() + rounds - (stillHasToPlay ? 1 : 0);
    }

    /** One of its tokens has changed. If it was playing in secret and now everybody sees it, everybody can know. */
    public Combat with(Token changed) {
        var same = fighters.stream()
                .map(each -> each.is(changed.id()) ? new Fighter(changed, each.initiative()) : each)
                .toList();
        var isPlaying = playing().filter(fighter -> fighter.is(changed.id())).isPresent();
        return isPlaying && !changed.isSecret()
                ? new Combat(map, same, List.of(new Turn(changed.id(), round(), false)))
                : new Combat(map, same, turns);
    }

    /**
     * A player does not find out about whoever they cannot see: not that they are there, and not that they are playing.
     * If they cannot see anybody, for them there is no combat.
     */
    public Optional<SeenCombat> seenBy(Viewer viewer) {
        var seen = fighters.stream()
                .filter(fighter -> fighter.token().visibleTo(viewer))
                .map(fighter -> new SeenCombat.SeenFighter(fighter.token().id(), fighter.initiative()))
                .toList();
        if (seen.isEmpty() && !viewer.dm()) {
            return Optional.empty();
        }
        var turn = turns.reversed().stream()
                .filter(each -> !each.secret() || isKnownTo(viewer, each))
                .findFirst();
        var playing = turn.map(Turn::who)
                .filter(who -> seen.stream().anyMatch(fighter -> fighter.token().equals(who)));
        return Optional.of(new SeenCombat(turn.map(Turn::round).orElse(0), playing, seen));
    }

    private boolean isKnownTo(Viewer viewer, Turn secret) {
        return viewer.dm()
                || fighter(secret.who())
                        .filter(fighter -> fighter.token().visibleTo(viewer))
                        .isPresent();
    }

    private Combat inOrder(Fighter fighter) {
        var place = IntStream.range(0, fighters.size())
                .filter(i -> fighter.goesBefore(fighters.get(i)))
                .findFirst()
                .orElse(fighters.size());
        var order = new ArrayList<>(fighters);
        order.add(place, fighter);
        return new Combat(map, order, turns);
    }

    private Fighter mustHave(TokenId id) {
        return fighter(id).orElseThrow(() -> new RefusedException(TabletopProblem.NOT_FIGHTING));
    }

    private List<Fighter> others(TokenId id) {
        return fighters.stream().filter(each -> !each.is(id)).toList();
    }

    /** Where it is in the order, or -1. */
    private static int placeOf(TokenId id, List<Fighter> order) {
        return IntStream.range(0, order.size())
                .filter(i -> order.get(i).is(id))
                .findFirst()
                .orElse(-1);
    }
}
