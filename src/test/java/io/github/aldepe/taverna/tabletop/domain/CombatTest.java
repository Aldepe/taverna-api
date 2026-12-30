package io.github.aldepe.taverna.tabletop.domain;

import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.INITIATIVE_NOT_VALID;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.NOT_A_TIE;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.NOT_FIGHTING;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.STATE_NOT_VALID;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.TOO_MANY_THINGS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Viewer;
import io.github.aldepe.taverna.tabletop.domain.SeenCombat.SeenFighter;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.IntSupplier;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

class CombatTest {

    private static final Viewer DM = new Viewer(AccountId.random(), true);
    private static final Viewer JON = new Viewer(AccountId.random(), false);
    private static final Viewer LUCIA = new Viewer(AccountId.random(), false);

    private final CampaignId campaign = CampaignId.random();
    private final MapId map = new MapId(UUID.randomUUID());

    private final Token aldric = character("Sir Aldric", JON, 1, false);
    private final Token lia = character("Lía", LUCIA, 4, false);
    private final Token goblin1 = monster("Trasgo 1", 2, false);
    private final Token goblin2 = monster("Trasgo 2", 2, false);
    private final Token ogre = monster("Ogro", -1, false);
    private final Token assassin = monster("Asesina", 3, true);

    @Test
    void theMonstersRollAtOnceAndTheEqualsTogether() {
        var combat = combat(dice(10, 15), goblin1, ogre, goblin2, aldric);

        assertThat(order(combat)).containsExactly("Ogro 14", "Trasgo 1 12", "Trasgo 2 12", "Sir Aldric ?");
        assertThat(combat.round()).isZero();
        // Another one that comes later goes with its equals too, and nobody rolls again.
        assertThat(order(combat.joinedBy(List.of(monster("trasgo 3", 2, false), ogre), dice())))
                .containsExactly("Ogro 14", "Trasgo 1 12", "Trasgo 2 12", "trasgo 3 12", "Sir Aldric ?");
    }

    @Test
    void whoeverHasASheetButNoPlayerRollsAtOnceToo() {
        var creature = Creatures.monster(campaign, "Téa", 38, 1);
        var tea = Creatures.on(map, creature.outOfItsSheet(creature.look(), 38, creature.stats()), false);

        assertThat(order(combat(dice(9), tea, aldric))).containsExactly("Téa 10", "Sir Aldric ?");
    }

    @Test
    void aStrongerGoblinIsNotLikeTheOthers() {
        var combat = combat(dice(10, 11), goblin1, monster("Trasgo 2", 3, false));

        assertThat(order(combat)).containsExactly("Trasgo 2 14", "Trasgo 1 12");
    }

    @Test
    void whoeverTiesGoesFirstIfItIsACharacterOrQuickerUntilTheDmSaysSomethingElse() {
        var combat = combat(dice(12, 11), goblin1, assassin, aldric, lia)
                .withInitiative(aldric.id(), 14)
                .withInitiative(lia.id(), 14);
        assertThat(order(combat)).containsExactly("Lía 14", "Sir Aldric 14", "Asesina 14", "Trasgo 1 14");

        var decided = combat.playingBefore(goblin1.id(), lia.id());
        assertThat(order(decided)).containsExactly("Trasgo 1 14", "Lía 14", "Sir Aldric 14", "Asesina 14");
        // Asking for it twice does not change anything, and neither does writing down the same number.
        assertThat(decided.playingBefore(goblin1.id(), lia.id())).isEqualTo(decided);
        assertThat(decided.withInitiative(goblin1.id(), 14)).isEqualTo(decided);

        refused(() -> combat.playingBefore(lia.id(), lia.id()), NOT_A_TIE);
        refused(() -> combat.withInitiative(goblin1.id(), 3).playingBefore(goblin1.id(), lia.id()), NOT_A_TIE);
    }

    @Test
    void theTurnsGoRound() {
        var combat = begun();
        assertThat(turn(combat)).isEqualTo("1: Lía");
        combat = combat.passed();
        assertThat(turn(combat)).isEqualTo("1: Sir Aldric");
        combat = combat.passed();
        assertThat(turn(combat)).isEqualTo("1: Trasgo 1");
        combat = combat.passed();
        assertThat(turn(combat)).isEqualTo("2: Lía");
        combat = combat.wentBack();
        assertThat(turn(combat)).isEqualTo("1: Trasgo 1");
        combat = combat.wentBack().wentBack();
        assertThat(turn(combat)).isEqualTo("1: Lía");
        // There is nothing before the first one.
        assertThat(combat.wentBack()).isEqualTo(combat);
    }

    @Test
    void aTurnIsSomebodysInARound() {
        var combat = begun();

        assertThat(combat.isTheTurnOf(Optional.of(lia.id()), 1)).isTrue();
        assertThat(combat.isTheTurnOf(Optional.of(lia.id()), 2)).isFalse();
        assertThat(combat.isTheTurnOf(Optional.of(aldric.id()), 1)).isFalse();
        assertThat(combat.isTheTurnOf(Optional.empty(), 0)).isFalse();
        assertThat(Combat.on(map).isTheTurnOf(Optional.empty(), 0)).isTrue();
    }

    @Test
    void whoeverHasNotWrittenTheirInitiativeHasNoTurnsYet() {
        var combat = combat(dice(10), goblin1, aldric, lia).withInitiative(lia.id(), 3);
        assertThat(turn(combat.passed())).isEqualTo("1: Trasgo 1");
        assertThat(turn(combat.passed().passed())).isEqualTo("1: Lía");
        assertThat(turn(combat.passed().passed().passed())).isEqualTo("2: Trasgo 1");

        // Whoever arrives late plays as soon as their place comes.
        var late = combat.passed().withInitiative(aldric.id(), 8);
        assertThat(turn(late)).isEqualTo("1: Trasgo 1");
        assertThat(turn(late.passed())).isEqualTo("1: Sir Aldric");
    }

    @Test
    void aMonsterThatHasFallenHasNoMoreTurnsButACharacterDoes() {
        var combat = begun().with(fallen(goblin1)).with(fallen(aldric));

        assertThat(turn(combat.passed())).isEqualTo("1: Sir Aldric");
        assertThat(turn(combat.passed().passed())).isEqualTo("2: Lía");
        assertThat(turn(combat.passed().passed().wentBack())).isEqualTo("1: Sir Aldric");
    }

    @Test
    void aloneOrWithNobodyLeftNothingBreaks() {
        var alone = combat(dice(10), goblin1).passed();
        assertThat(turn(alone.passed())).isEqualTo("2: Trasgo 1");
        assertThat(turn(alone.passed().wentBack())).isEqualTo("1: Trasgo 1");

        var over = alone.with(fallen(goblin1));
        assertThat(over.passed()).isEqualTo(over);
        assertThat(over.wentBack()).isEqualTo(over);
        assertThat(over.without(goblin1.id()).playing()).isEmpty();
        assertThat(over.without(goblin1.id()).passed().playing()).isEmpty();
        assertThat(Combat.on(map).passed().round()).isZero();
        assertThat(Combat.on(map).wentBack().round()).isZero();
    }

    @Test
    void ifWhoeverIsPlayingGoesAwayTheTurnIsForTheNextOne() {
        var combat = begun();

        assertThat(turn(combat.without(lia.id()))).isEqualTo("1: Sir Aldric");
        assertThat(turn(combat.without(goblin1.id()))).isEqualTo("1: Lía");
        assertThat(turn(combat.passed().passed().without(goblin1.id()))).isEqualTo("2: Lía");
    }

    @Test
    void anInitiativeCanChangeInTheMiddleAndTheTurnStaysWhereItWas() {
        var combat = begun().passed().withInitiative(aldric.id(), 2);

        assertThat(turn(combat)).isEqualTo("1: Sir Aldric");
        assertThat(turn(combat.passed())).isEqualTo("2: Lía");
        refused(() -> combat.withInitiative(ogre.id(), 12), NOT_FIGHTING);
        refused(() -> combat.withInitiative(lia.id(), 100), INITIATIVE_NOT_VALID);
        refused(() -> combat.withInitiative(lia.id(), Integer.MIN_VALUE), INITIATIVE_NOT_VALID);
    }

    /** The one who is hidden goes between the two players. */
    @Test
    void theTurnOfSomebodyHiddenDoesNotExistForThePlayers() {
        var combat = combat(dice(12, 5), assassin, goblin1, lia, aldric)
                .withInitiative(lia.id(), 20)
                .withInitiative(aldric.id(), 10)
                .passed();
        assertThat(turnSeen(JON, combat)).isEqualTo("1: Lía");
        var before = combat.seenBy(JON);

        combat = combat.passed();
        assertThat(turnSeen(DM, combat)).isEqualTo("1: Asesina");
        assertThat(combat.seenBy(JON)).isEqualTo(before);
        assertThat(combat.seenBy(JON).orElseThrow().fighters())
                .extracting(SeenFighter::token)
                .containsExactly(lia.id(), aldric.id(), goblin1.id());

        combat = combat.passed();
        assertThat(turnSeen(JON, combat)).isEqualTo("1: Sir Aldric");
        // Going back to the secret turn is not seen either.
        assertThat(combat.wentBack().seenBy(JON)).isEqualTo(combat.seenBy(JON));
    }

    @Test
    void ifSomebodyHiddenGoesFirstThePlayersDoNotKnowThatItHasBegun() {
        var combat = combat(dice(20, 5), assassin, goblin1, lia).withInitiative(lia.id(), 20);
        var before = combat.seenBy(LUCIA);

        combat = combat.passed();

        assertThat(turnSeen(DM, combat)).isEqualTo("1: Asesina");
        assertThat(combat.seenBy(LUCIA)).isEqualTo(before);
        assertThat(combat.seenBy(LUCIA).orElseThrow().round()).isZero();
    }

    @Test
    void whoeverComesOutOfHidingInTheirTurnIsSeenPlaying() {
        var combat = combat(dice(12, 5), assassin, goblin1, lia)
                .withInitiative(lia.id(), 20)
                .passed()
                .passed();

        var seen = combat.with(assassin.hidden(false));

        assertThat(turnSeen(JON, seen)).isEqualTo("1: Asesina");
        // But if they only come out later, nobody finds out what they did before.
        var later = combat.passed().with(assassin.hidden(false));
        assertThat(turnSeen(JON, later)).isEqualTo("1: Trasgo 1");
    }

    /** Goblins do it all the time. The turn does not go back to whoever played before. */
    @Test
    void whoeverHidesInTheirTurnLeavesNobodyPlaying() {
        var combat = begun().passed().passed();
        assertThat(turnSeen(JON, combat)).isEqualTo("1: Trasgo 1");

        combat = combat.with(goblin1.hidden(true));
        assertThat(turnSeen(JON, combat)).isEqualTo("1: nobody");
        assertThat(turnSeen(DM, combat)).isEqualTo("1: Trasgo 1");

        combat = combat.passed();
        assertThat(turnSeen(JON, combat)).isEqualTo("2: Lía");
        combat = combat.passed().passed();
        assertThat(turnSeen(JON, combat)).isEqualTo("2: Sir Aldric");
    }

    @Test
    void whoeverPlaysWithSomebodyHiddenIsTheOnlyPlayerWhoSeesTheirTurn() {
        var familiar = character("Búho", LUCIA, 0, true);
        var combat = combat(dice(10, 1), assassin, goblin1, aldric, familiar)
                .withInitiative(aldric.id(), 20)
                .withInitiative(familiar.id(), 15)
                .passed()
                .passed();
        assertThat(turnSeen(LUCIA, combat)).isEqualTo("1: Búho");
        assertThat(turnSeen(JON, combat)).isEqualTo("1: Sir Aldric");

        // Now somebody that neither of the two can see: each one goes on seeing the last one that they saw.
        combat = combat.passed();
        assertThat(turnSeen(DM, combat)).isEqualTo("1: Asesina");
        assertThat(turnSeen(LUCIA, combat)).isEqualTo("1: Búho");
        assertThat(turnSeen(JON, combat)).isEqualTo("1: Sir Aldric");
        assertThat(combat.turns()).hasSize(3);
        assertThat(combat.passed().turns()).hasSize(1);
    }

    @Test
    void whatIsRememberedDoesNotGrowWhileOnlyTheHiddenPlay() {
        var other = monster("Sombra", 0, true);
        var combat = combat(dice(10, 9), assassin, other, lia)
                .withInitiative(lia.id(), 20)
                .passed();
        combat = combat.with(fallen(monsterInstead(lia)));

        for (var i = 0; i < 20; i++) {
            combat = combat.passed();
        }

        assertThat(combat.round()).isGreaterThan(5);
        assertThat(combat.turns()).hasSizeLessThanOrEqualTo(3);
        assertThat(turnSeen(JON, combat)).isEqualTo("1: Lía");
    }

    @Test
    void ifEverybodyIsHiddenThereIsNoCombatForThePlayers() {
        var combat = combat(dice(10), assassin).passed();

        assertThat(combat.seenBy(JON)).isEmpty();
        assertThat(combat.seenBy(DM)).isPresent();
        assertThat(Combat.on(map).seenBy(DM)).isPresent();
        assertThat(Combat.on(map).seenBy(JON)).isEmpty();
    }

    @Test
    void aStateLastsAsManyTurnsOfWhoeverSuffersIt() {
        // Lía, Aldric, the goblin.
        var combat = begun().passed();

        // The goblin has not played yet in this round, Aldric is playing and Lía has already played.
        assertThat(combat.lastRoundOfAState(goblin1.id(), 1)).isEqualTo(1);
        assertThat(combat.lastRoundOfAState(aldric.id(), 1)).isEqualTo(2);
        assertThat(combat.lastRoundOfAState(lia.id(), 1)).isEqualTo(2);
        assertThat(combat.lastRoundOfAState(goblin1.id(), 10)).isEqualTo(10);
        // Before the first round, everybody has all of them ahead.
        assertThat(combat(dice(10), goblin1).lastRoundOfAState(goblin1.id(), 1)).isEqualTo(1);
        refused(() -> combat.lastRoundOfAState(lia.id(), 0), STATE_NOT_VALID);
        refused(() -> combat.lastRoundOfAState(lia.id(), 101), STATE_NOT_VALID);
        refused(() -> combat.lastRoundOfAState(ogre.id(), 1), NOT_FIGHTING);
    }

    @Test
    void aCombatHasRoomForSoMany() {
        var crowd = Collections.nCopies(Combat.MAX_FIGHTERS + 1, 0).stream()
                .map(i -> monster("Rata", 0, false))
                .toList();

        refused(() -> Combat.on(map).joinedBy(crowd, () -> 10), TOO_MANY_THINGS);
        Combat.on(map).joinedBy(crowd.subList(1, crowd.size()), () -> 10);
    }

    /** Lía, Sir Aldric and a goblin, in that order. */
    private Combat begun() {
        return combat(dice(5), goblin1, aldric, lia)
                .withInitiative(aldric.id(), 12)
                .withInitiative(lia.id(), 18)
                .passed();
    }

    private Combat combat(IntSupplier die, Token... tokens) {
        return Combat.on(map).joinedBy(List.of(tokens), die);
    }

    private static IntSupplier dice(Integer... numbers) {
        return new ArrayDeque<>(List.of(numbers))::removeFirst;
    }

    private Token monster(String name, int bonus, boolean hidden) {
        return Creatures.on(map, Creatures.monster(campaign, name, 7, bonus), hidden);
    }

    private Token character(String name, Viewer player, int bonus, boolean hidden) {
        return Creatures.on(map, Creatures.character(campaign, name, player.account(), 20, bonus), hidden);
    }

    private static Token fallen(Token token) {
        var creature = token.creature();
        var struck = creature.struck(new BlowId(UUID.randomUUID()), BlowKind.HURT, 100, DM.account(), Instant.EPOCH);
        return token.standingFor(struck.creature());
    }

    private static Token monsterInstead(Token character) {
        var creature = character.creature();
        return character.standingFor(creature.looking(creature.look().withoutOwner()));
    }

    private static List<String> order(Combat combat) {
        return combat.fighters().stream()
                .map(fighter -> fighter.token().creature().look().name() + " "
                        + fighter.initiative().map(String::valueOf).orElse("?"))
                .toList();
    }

    private static String turn(Combat combat) {
        return turnSeen(DM, combat);
    }

    private static String turnSeen(Viewer viewer, Combat combat) {
        var seen = combat.seenBy(viewer).orElseThrow();
        return seen.round() + ": "
                + seen.playing()
                        .flatMap(combat::fighter)
                        .map(fighter -> fighter.token().creature().look().name())
                        .orElse("nobody");
    }

    private static void refused(ThrowingCallable action, TabletopProblem reason) {
        assertThatExceptionOfType(RefusedException.class).isThrownBy(action).returns(reason, RefusedException::reason);
    }
}
