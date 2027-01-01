package io.github.aldepe.taverna.tabletop.application;

import static io.github.aldepe.taverna.archive.NoTrash.NO_TRASH;
import static io.github.aldepe.taverna.tabletop.application.PlayTable.CLOCK;
import static io.github.aldepe.taverna.tabletop.application.PlayTable.DM;
import static io.github.aldepe.taverna.tabletop.application.PlayTable.JON;
import static io.github.aldepe.taverna.tabletop.application.PlayTable.LUCIA;
import static io.github.aldepe.taverna.tabletop.application.PlayTable.STRANGER;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.CREATURE_ALREADY_HERE;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.INITIATIVE_WRITTEN;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.MAP_NOT_FOUND;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.NOT_FIGHTING;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.NOT_YOUR_TOKEN;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.NOT_YOUR_TURN;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.NO_COMBAT;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.TOKEN_CHANGED;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.TOKEN_NOT_FOUND;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.TOKEN_NOT_VALID;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.WITHOUT_HEALTH;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.Reason;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.tabletop.application.PlayTable.Campaigns;
import io.github.aldepe.taverna.tabletop.application.PutToken.NewToken;
import io.github.aldepe.taverna.tabletop.application.Strike.Target;
import io.github.aldepe.taverna.tabletop.domain.BlowId;
import io.github.aldepe.taverna.tabletop.domain.BlowKind;
import io.github.aldepe.taverna.tabletop.domain.Condition;
import io.github.aldepe.taverna.tabletop.domain.Creature;
import io.github.aldepe.taverna.tabletop.domain.Creatures;
import io.github.aldepe.taverna.tabletop.domain.Grid;
import io.github.aldepe.taverna.tabletop.domain.GridKind;
import io.github.aldepe.taverna.tabletop.domain.Health;
import io.github.aldepe.taverna.tabletop.domain.HealthRules;
import io.github.aldepe.taverna.tabletop.domain.HealthSeen;
import io.github.aldepe.taverna.tabletop.domain.HealthShown;
import io.github.aldepe.taverna.tabletop.domain.Point;
import io.github.aldepe.taverna.tabletop.domain.SeenCombat;
import io.github.aldepe.taverna.tabletop.domain.SeenMap;
import io.github.aldepe.taverna.tabletop.domain.State;
import io.github.aldepe.taverna.tabletop.domain.Stats;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TableChanged;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TokenGone;
import io.github.aldepe.taverna.tabletop.domain.TableNews.CombatSeen;
import io.github.aldepe.taverna.tabletop.domain.TableNews.SeenBlow;
import io.github.aldepe.taverna.tabletop.domain.TableNews.TokenSeen;
import io.github.aldepe.taverna.tabletop.domain.Token;
import io.github.aldepe.taverna.tabletop.domain.Wounds;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Sir Aldric is of Jon, Lía is of Lucía, and the goblin and the assassin are of the DM. Only the assassin is hidden. */
class CombatRulesTest {

    private static final Grid GRID = new Grid(GridKind.SQUARE, 100, new Point(0, 0), true, 1.5);

    private final PlayTable table = new PlayTable();
    private final CampaignId campaign = CampaignId.random();
    private MapId coast;
    private MapId cave;
    private TokenId aldric;
    private TokenId lia;
    private TokenId goblin;
    private TokenId assassin;

    @BeforeEach
    void fourOfThemOnTheMapThatIsOnTheTable() {
        coast = addMap();
        cave = addMap();
        new ShowMap(table.desk, table.heldTokens, table.told::add, List.of()).execute(campaign, DM, Optional.of(coast));
        aldric = put(coast, Creatures.character(campaign, "Sir Aldric", JON, 44, 1), false);
        lia = put(coast, Creatures.character(campaign, "Lía", LUCIA, 28, 4), false);
        goblin = put(coast, Creatures.monster(campaign, "Trasgo", 20, 2), false);
        assassin = put(coast, Creatures.monster(campaign, "Asesina", 78, 3), true);
        table.told.clear();
    }

    static Stream<Arguments> thingsOfTheDm() {
        return Stream.of(
                thing(
                        "begin a combat",
                        (test, who) -> test.run().join(test.campaign, test.coast, who, List.of(test.goblin))),
                thing(
                        "take somebody out of a combat",
                        (test, who) -> test.run().leave(test.campaign, test.coast, who, test.goblin)),
                thing("end a combat", (test, who) -> test.run().end(test.campaign, test.coast, who)),
                thing(
                        "go back to the turn before",
                        (test, who) -> new PassTurn(test.table.desk, test.table.pieces, test.table.dice)
                                .goBack(test.campaign, test.coast, who, Optional.empty(), 0)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("thingsOfTheDm")
    void onlyTheDmCan(String name, Action action) {
        table.dice.next.add(10);
        run().join(campaign, coast, DM, List.of(goblin));
        table.told.clear();

        refused(() -> action.execute(this, STRANGER), Campaigns.NOT_FOUND);
        refused(() -> action.execute(this, JON), Campaigns.ONLY_THE_DM);
        assertThat(table.told).isEmpty();
        action.execute(this, DM);
    }

    @Test
    void onlyTheDmDecidesWhoGoesFirstWhenTheyTie() {
        begin();
        initiative().write(campaign, coast, DM, aldric, 12);

        refused(() -> run().playBefore(campaign, coast, JON, aldric, goblin), Campaigns.ONLY_THE_DM);
        run().playBefore(campaign, coast, DM, goblin, aldric);

        assertThat(combatSeenBy(JON).orElseThrow().fighters())
                .extracting(SeenCombat.SeenFighter::token)
                .containsExactly(goblin, aldric, lia);
    }

    @Test
    void aWholeRound() {
        table.dice.next.addAll(List.of(10, 20));
        run().join(campaign, coast, DM, List.of(aldric, lia, goblin, assassin));
        // The players see the ones that they can see, still without beginning.
        assertThat(combatSeenBy(JON).orElseThrow().fighters()).hasSize(3);
        initiative().write(campaign, coast, JON, aldric, 17);
        table.dice.next.add(3);
        initiative().roll(campaign, coast, LUCIA, lia);
        table.told.clear();

        // The assassin has 23, but only the DM finds out.
        pass(DM, null, 0);
        assertThat(turnSeenBy(DM)).isEqualTo("1: Asesina");
        assertThat(table.heardBy(JON)).isEmpty();
        pass(DM, assassin, 1);
        assertThat(turnSeenBy(JON)).isEqualTo("1: Sir Aldric");
        pass(JON, aldric, 1);
        assertThat(turnSeenBy(JON)).isEqualTo("1: Trasgo");
        pass(DM, goblin, 1);
        assertThat(turnSeenBy(LUCIA)).isEqualTo("1: Lía");
        table.told.clear();
        pass(LUCIA, lia, 1);
        assertThat(turnSeenBy(DM)).isEqualTo("2: Asesina");
        assertThat(turnSeenBy(LUCIA)).isEqualTo("1: Lía");
        assertThat(table.heardBy(LUCIA)).isEmpty();

        run().end(campaign, coast, DM);
        assertThat(combatSeenBy(DM)).isEmpty();
        assertThat(table.heardBy(JON))
                .singleElement()
                .isInstanceOfSatisfying(
                        CombatSeen.class, news -> assertThat(news.combat()).isEmpty());
        // Once it has ended, ending it again does nothing.
        run().end(campaign, coast, DM);
        assertThat(table.heardBy(DM)).hasSize(2);
    }

    @Test
    void passingTheSameTurnTwiceOnlyPassesItOnce() {
        begin();
        pass(DM, null, 0);
        pass(DM, null, 0);
        assertThat(turnSeenBy(DM)).isEqualTo("1: Trasgo");
        pass(DM, goblin, 1);
        pass(DM, goblin, 1);
        assertThat(turnSeenBy(DM)).isEqualTo("1: Lía");

        new PassTurn(table.desk, table.pieces, table.dice).goBack(campaign, coast, DM, Optional.of(lia), 1);
        new PassTurn(table.desk, table.pieces, table.dice).goBack(campaign, coast, DM, Optional.of(lia), 1);
        assertThat(turnSeenBy(DM)).isEqualTo("1: Trasgo");
    }

    @Test
    void aPlayerOnlyEndsTheirTurn() {
        begin();
        refused(() -> pass(JON, null, 0), NOT_YOUR_TURN);
        pass(DM, null, 0);
        refused(() -> pass(JON, goblin, 1), NOT_YOUR_TOKEN);
        refused(() -> pass(JON, assassin, 1), TOKEN_NOT_FOUND);
        // It is not their turn yet, so there is nothing to end.
        pass(LUCIA, lia, 1);
        assertThat(turnSeenBy(DM)).isEqualTo("1: Trasgo");
        pass(DM, goblin, 1);
        refused(() -> pass(JON, lia, 1), NOT_YOUR_TOKEN);
        pass(LUCIA, lia, 1);
        assertThat(turnSeenBy(DM)).isEqualTo("1: Sir Aldric");
    }

    @Test
    void eachPlayerWritesTheirInitiativeUntilTheFirstRound() {
        begin();
        refused(() -> initiative().write(campaign, coast, JON, lia, 20), NOT_YOUR_TOKEN);
        refused(() -> initiative().roll(campaign, coast, JON, goblin), NOT_YOUR_TOKEN);
        initiative().write(campaign, coast, JON, aldric, 12);
        initiative().write(campaign, coast, JON, aldric, 13);

        // Whoever already has one does not roll until they like it.
        initiative().roll(campaign, coast, JON, aldric);
        assertThat(initiativeOf(aldric)).contains(13);

        pass(DM, null, 0);
        refused(() -> initiative().write(campaign, coast, JON, aldric, 20), INITIATIVE_WRITTEN);
        initiative().write(campaign, coast, DM, aldric, 4);
        assertThat(initiativeOf(aldric)).contains(4);
    }

    @Test
    void whoeverArrivesLateCanStillWriteTheirs() {
        table.dice.next.add(10);
        run().join(campaign, coast, DM, List.of(goblin));
        pass(DM, null, 0);
        run().join(campaign, coast, DM, List.of(aldric, goblin));

        initiative().write(campaign, coast, JON, aldric, 20);

        refused(() -> initiative().write(campaign, coast, JON, aldric, 21), INITIATIVE_WRITTEN);
    }

    /** Saying no would tell them that somebody hidden is already playing. */
    @Test
    void whileThePlayersDoNotKnowThatItHasBegunTheyCanCorrectTheirs() {
        table.dice.next.add(20);
        run().join(campaign, coast, DM, List.of(assassin, aldric));
        initiative().write(campaign, coast, JON, aldric, 5);
        pass(DM, null, 0);

        initiative().write(campaign, coast, JON, aldric, 6);

        assertThat(initiativeOf(aldric)).contains(6);
    }

    @Test
    void aCombatOfOnlyHiddenOnesDoesNotExistForThePlayers() {
        table.dice.next.add(10);
        run().join(campaign, coast, DM, List.of(assassin));

        assertThat(table.heardBy(JON)).isEmpty();
        assertThat(table.heardBy(DM)).hasSize(1);
        assertThat(combatSeenBy(JON)).isEmpty();
        // The same answer as if there were none.
        refused(() -> initiative().roll(campaign, coast, JON, aldric), NO_COMBAT);
        refused(() -> pass(JON, aldric, 1), NO_COMBAT);
        run().end(campaign, coast, DM);
        refused(() -> initiative().roll(campaign, coast, JON, aldric), NO_COMBAT);
        refused(() -> pass(JON, aldric, 1), NO_COMBAT);
        assertThat(table.heardBy(JON)).isEmpty();
    }

    @Test
    void theCombatOfAMapThatIsWaitingDoesNotExistForThePlayers() {
        var dragon = put(cave, Creatures.monster(campaign, "Dragón", 200, 0), false);
        table.told.clear();
        table.dice.next.add(10);
        run().join(campaign, cave, DM, List.of(dragon));

        assertThat(table.heardBy(JON)).isEmpty();
        refused(
                () -> new PassTurn(table.desk, table.pieces, table.dice)
                        .execute(campaign, cave, JON, Optional.of(dragon), 0),
                MAP_NOT_FOUND);
        refused(() -> strike(JON, cave, BlowKind.HURT, 5, dragon), MAP_NOT_FOUND);
    }

    @Test
    void aBlowIsToldToEachOneAsMuchAsTheyCanKnow() {
        strike(DM, coast, BlowKind.HURT, 12, goblin);

        assertThat(table.heardBy(DM)).singleElement().isInstanceOfSatisfying(TokenSeen.class, news -> {
            assertThat(news.token().creature().health()).contains(new HealthSeen.Numbers(new Health(20, 8, 0)));
            assertThat(news.blow()).contains(new SeenBlow(BlowKind.HURT, Optional.of(12)));
        });
        assertThat(table.heardBy(JON)).singleElement().isInstanceOfSatisfying(TokenSeen.class, news -> {
            assertThat(news.token().creature().health()).contains(new HealthSeen.Word(Wounds.BLOODIED));
            assertThat(news.token().creature().sheet()).isEmpty();
            assertThat(news.blow()).contains(new SeenBlow(BlowKind.HURT, Optional.empty()));
        });
        table.told.clear();

        // The players do not find out about the blows on somebody whose health is a secret, until they fall.
        edit().healthShown(campaign, coast, DM, goblin, Optional.of(HealthShown.NOTHING));
        table.told.clear();
        strike(DM, coast, BlowKind.HURT, 3, goblin);
        assertThat(table.heardBy(JON)).isEmpty();
        strike(DM, coast, BlowKind.HURT, 30, goblin);
        assertThat(table.heardBy(JON)).singleElement().isInstanceOfSatisfying(TokenSeen.class, news -> {
            assertThat(news.token().creature().fallen()).isTrue();
            assertThat(news.token().creature().health()).isEmpty();
            assertThat(news.blow()).isEmpty();
        });
        table.told.clear();

        strike(DM, coast, BlowKind.HURT, 30, assassin);
        assertThat(table.heardBy(DM)).hasSize(1);
        assertThat(table.heardBy(JON)).isEmpty();
    }

    @Test
    void eachPlayerOnlyTouchesTheHealthOfTheirCharacter() {
        strike(JON, coast, BlowKind.HURT, 5, aldric);
        assertThat(healthOf(aldric)).isEqualTo(new Health(44, 39, 0));

        refused(() -> strike(JON, coast, BlowKind.HURT, 5, lia), NOT_YOUR_TOKEN);
        refused(() -> strike(JON, coast, BlowKind.HURT, 5, goblin), NOT_YOUR_TOKEN);
        refused(() -> strike(JON, coast, BlowKind.HURT, 5, assassin), TOKEN_NOT_FOUND);
        refused(() -> strike(STRANGER, coast, BlowKind.HURT, 5, aldric), Campaigns.NOT_FOUND);
        assertThat(healthOf(goblin)).isEqualTo(Health.full(20));
    }

    @Test
    void aBlowThatArrivesTwiceOnlyHurtsOnce() {
        var fireball = List.of(target(goblin, false), target(lia, true), target(assassin, true));
        strike().execute(campaign, coast, DM, BlowKind.HURT, 13, fireball);
        table.told.clear();
        strike().execute(campaign, coast, DM, BlowKind.HURT, 13, fireball);

        assertThat(healthOf(goblin)).isEqualTo(new Health(20, 7, 0));
        // Half of thirteen is six.
        assertThat(healthOf(lia)).isEqualTo(new Health(28, 22, 0));
        assertThat(healthOf(assassin)).isEqualTo(new Health(78, 72, 0));
        assertThat(table.told).isEmpty();
        assertThat(table.blows.saved).hasSize(3).allSatisfy((id, blow) -> {
            assertThat(blow.by()).contains(DM);
            assertThat(blow.at()).isEqualTo(CLOCK.instant());
        });

        var blows = fireball.stream().map(Target::blow).toList();
        strike().undo(campaign, coast, DM, blows);
        strike().undo(campaign, coast, DM, blows);
        assertThat(healthOf(goblin)).isEqualTo(Health.full(20));
        assertThat(healthOf(lia)).isEqualTo(Health.full(28));
        assertThat(table.blows.saved.values()).allMatch(blow -> blow.undone());
        // Not even after undoing it does the same message hurt again.
        strike().execute(campaign, coast, DM, BlowKind.HURT, 13, fireball);
        assertThat(healthOf(goblin)).isEqualTo(Health.full(20));
    }

    @Test
    void aPlayerOnlyUndoesWhatHappenedToTheirCharacter() {
        var onAldric = target(aldric, false);
        var onGoblin = target(goblin, false);
        strike().execute(campaign, coast, DM, BlowKind.HURT, 5, List.of(onAldric, onGoblin));

        refused(() -> strike().undo(campaign, coast, JON, List.of(onGoblin.blow())), NOT_YOUR_TOKEN);
        strike().undo(campaign, coast, JON, List.of(onAldric.blow()));

        assertThat(healthOf(aldric)).isEqualTo(Health.full(44));
        assertThat(healthOf(goblin)).isEqualTo(new Health(20, 15, 0));
        // What nobody knows, or is not there any more, is not a problem.
        new RemoveToken(table.desk, table.pieces).execute(campaign, coast, DM, goblin);
        strike().undo(campaign, coast, DM, List.of(onGoblin.blow(), new BlowId(UUID.randomUUID())));
    }

    @Test
    void theHealthOfACharacterIsTheSameOnEveryMap() {
        var creature = creatureOf(aldric);
        var inTheCave = put(cave, creature, false);
        refused(() -> put(cave, creature, false), CREATURE_ALREADY_HERE);
        table.told.clear();

        strike(JON, coast, BlowKind.HURT, 10, aldric);

        assertThat(healthOf(inTheCave)).isEqualTo(new Health(44, 34, 0));
        // The DM hears about the two tokens, and the players only about the one that they have in front of them.
        assertThat(table.heardBy(DM)).hasSize(2);
        assertThat(table.heardBy(JON)).hasSize(1);
    }

    @Test
    void aCharacterStaysWithoutTokensAndAMonsterGoesWithItsLastOne() {
        var remove = new RemoveToken(table.desk, table.pieces);
        strike(DM, coast, BlowKind.HURT, 10, aldric);
        var hurt = creatureOf(aldric);
        var gone = creatureOf(goblin);

        remove.execute(campaign, coast, DM, aldric);
        remove.execute(campaign, coast, DM, goblin);

        assertThat(table.creatures.find(gone.id())).isEmpty();
        assertThat(new ListCharacters(table.seats, table.tables, table.creatures)
                        .execute(campaign, DM)
                        .characters())
                .extracting(creature -> creature.look().name())
                .containsExactly("Sir Aldric", "Lía");
        // It comes back as it was, whatever the web says about it.
        assertThat(healthOf(put(coast, as(hurt, "Otro"), false))).isEqualTo(new Health(44, 34, 0));
    }

    @Test
    void deletingAMapTakesItsMonstersButNotItsCharacters() {
        new DeleteMap(table.desk, table.maps, table.creatures, table.hands, table.images, table.told::add, NO_TRASH)
                .execute(campaign, cave, DM);
        assertThat(table.creatures.count(campaign)).isEqualTo(4);

        // In the tests nobody takes the tokens away with their map, as the database does.
        table.tokens.on(coast).forEach(token -> table.tokens.delete(token.id()));
        new DeleteMap(table.desk, table.maps, table.creatures, table.hands, table.images, table.told::add, NO_TRASH)
                .execute(campaign, coast, DM);
        assertThat(table.creatures.charactersIn(campaign)).hasSize(2);
        assertThat(table.creatures.count(campaign)).isEqualTo(2);
    }

    @Test
    void deletingACharacterTakesItsTokensFromEveryMap() {
        begin();
        var creature = creatureOf(aldric);
        put(cave, creature, false);
        table.told.clear();

        new DeleteCharacter(table.desk, table.pieces, table.creatures, NO_TRASH).execute(campaign, DM, creature.id());

        assertThat(table.tokens.of(creature.id())).isEmpty();
        assertThat(table.creatures.find(creature.id())).isEmpty();
        assertThat(table.heardBy(JON)).hasExactlyElementsOfTypes(CombatSeen.class, TokenGone.class);
        assertThat(combatSeenBy(JON).orElseThrow().fighters()).hasSize(2);
    }

    @Test
    void nobodyPutsACreatureOfAnotherCampaign() {
        var foreign = Creatures.monster(CampaignId.random(), "Dragón", 200, 0);
        table.creatures.add(foreign);

        refused(() -> put(coast, foreign, false), TOKEN_NOT_VALID);
    }

    @Test
    void whatIsOfAnotherCampaignCannotBeTouchedFromThisOne() {
        var foreign = Creatures.monster(CampaignId.random(), "Dragón", 200, 0);
        var struck = foreign.struck(new BlowId(UUID.randomUUID()), BlowKind.HURT, 50, STRANGER, CLOCK.instant());
        table.creatures.add(struck.creature());
        table.blows.add(foreign, struck.blow());

        strike().undo(campaign, coast, DM, List.of(struck.blow().id()));
        new DeleteCharacter(table.desk, table.pieces, table.creatures, NO_TRASH).execute(campaign, DM, foreign.id());

        // Not even with an error, which would say that there is such a thing.
        assertThat(table.creatures.find(foreign.id())).contains(struck.creature());
        assertThat(table.blows.find(struck.blow().id())).get().matches(blow -> !blow.undone());
        assertThat(table.told).isEmpty();
    }

    @Test
    void takingATokenAwayInItsTurnGivesTheTurnToTheNextOne() {
        begin();
        pass(DM, null, 0);
        table.told.clear();

        new RemoveToken(table.desk, table.pieces).execute(campaign, coast, DM, goblin);

        assertThat(turnSeenBy(JON)).isEqualTo("1: Lía");
        assertThat(table.heardBy(JON)).hasExactlyElementsOfTypes(CombatSeen.class, TokenGone.class);
    }

    @Test
    void hidingSomebodyTakesThemOutOfTheCombatOfThePlayers() {
        begin();
        table.told.clear();

        hide(goblin, true);
        assertThat(table.heardBy(JON)).hasExactlyElementsOfTypes(TokenGone.class, CombatSeen.class);
        assertThat(combatSeenBy(JON).orElseThrow().fighters())
                .extracting(SeenCombat.SeenFighter::token)
                .containsExactly(lia, aldric);
        assertThat(combatSeenBy(DM).orElseThrow().fighters()).hasSize(3);

        table.told.clear();
        hide(goblin, false);
        assertThat(table.heardBy(JON)).hasExactlyElementsOfTypes(TokenSeen.class, CombatSeen.class);
    }

    @Test
    void whoeverComesOutOfHidingWhileTheyPlayIsRememberedAsPlaying() {
        table.dice.next.add(20);
        run().join(campaign, coast, DM, List.of(assassin, aldric));
        initiative().write(campaign, coast, JON, aldric, 5);
        pass(DM, null, 0);
        hide(assassin, false);
        assertThat(turnSeenBy(JON)).isEqualTo("1: Asesina");

        // And if they hide again before their turn is over, the players already know that it was theirs.
        hide(assassin, true);
        assertThat(turnSeenBy(JON)).isEqualTo("1: nobody");
    }

    @Test
    void aStateEndsWithTheTurnOfWhoeverSuffersIt() {
        begin();
        pass(DM, null, 0);
        states().put(campaign, coast, DM, goblin, Condition.POISONED, 1, Optional.of(1));
        states().put(campaign, coast, DM, goblin, Condition.PRONE, 1, Optional.empty());
        states().put(campaign, coast, LUCIA, lia, Condition.FRIGHTENED, 1, Optional.of(1));

        // The turn in which it was put does not count for the goblin, but Lía still had hers ahead.
        pass(DM, goblin, 1);
        assertThat(conditionsOf(goblin)).containsExactly(Condition.POISONED, Condition.PRONE);
        table.told.clear();
        pass(LUCIA, lia, 1);
        assertThat(conditionsOf(lia)).isEmpty();
        assertThat(table.heardBy(JON)).hasExactlyElementsOfTypes(CombatSeen.class, TokenSeen.class);
        pass(DM, aldric, 1);
        pass(DM, goblin, 2);
        assertThat(conditionsOf(goblin)).containsExactly(Condition.PRONE);
    }

    @Test
    void withTheCombatEndTheStatesThatWereCountingRounds() {
        begin();
        states().put(campaign, coast, DM, goblin, Condition.POISONED, 1, Optional.of(10));
        states().put(campaign, coast, JON, aldric, Condition.EXHAUSTION, 2, Optional.empty());
        states().put(campaign, coast, JON, aldric, Condition.BLINDED, 1, Optional.of(3));

        run().leave(campaign, coast, DM, aldric);
        assertThat(conditionsOf(aldric)).containsExactly(Condition.EXHAUSTION);
        run().end(campaign, coast, DM);
        assertThat(conditionsOf(goblin)).isEmpty();
    }

    @Test
    void eachPlayerPutsTheStatesOnTheirCharacter() {
        refused(() -> states().put(campaign, coast, JON, goblin, Condition.PRONE, 1, Optional.empty()), NOT_YOUR_TOKEN);
        refused(() -> states().takeAway(campaign, coast, JON, lia, Condition.PRONE), NOT_YOUR_TOKEN);
        states().put(campaign, coast, JON, aldric, Condition.PRONE, 1, Optional.empty());
        assertThat(conditionsOf(aldric)).containsExactly(Condition.PRONE);
        states().takeAway(campaign, coast, DM, aldric, Condition.PRONE);
        assertThat(conditionsOf(aldric)).isEmpty();

        // Nobody counts rounds without a combat, or for whoever is not in it.
        refused(() -> states().put(campaign, coast, DM, goblin, Condition.PRONE, 1, Optional.of(1)), NO_COMBAT);
        begin();
        refused(() -> states().put(campaign, coast, DM, assassin, Condition.PRONE, 1, Optional.of(1)), NOT_FIGHTING);
    }

    @Test
    void whatOnlyTheDmKnowsIsNotToldToThePlayers() {
        edit().notes(campaign, coast, DM, aldric, "Es el hijo perdido del rey");
        edit().numbers(
                        campaign,
                        coast,
                        DM,
                        goblin,
                        Optional.of(20),
                        new Stats(Optional.of(15), 2, "9 m"),
                        creatureOf(goblin).version());

        assertThat(table.heardBy(DM)).hasSize(2);
        assertThat(table.heardBy(JON)).isEmpty();
        assertThat(table.heardBy(LUCIA)).isEmpty();
    }

    @Test
    void whoeverPlaysWithACharacterCanChangeItsNumbers() {
        var stats = new Stats(Optional.of(18), 2, "9 m, vuela 18 m");
        edit().numbers(campaign, coast, JON, aldric, Optional.of(50), stats, 0);

        assertThat(healthOf(aldric)).isEqualTo(Health.full(50));
        assertThat(creatureOf(aldric).stats()).isEqualTo(stats);
        refused(() -> edit().numbers(campaign, coast, JON, aldric, Optional.of(60), stats, 0), TOKEN_CHANGED);
        refused(() -> edit().numbers(campaign, coast, JON, lia, Optional.of(1), stats, 0), NOT_YOUR_TOKEN);
        refused(
                () -> edit().look(
                                campaign, coast, JON, aldric, creatureOf(aldric).look(), 1),
                Campaigns.ONLY_THE_DM);

        edit().numbers(campaign, coast, JON, aldric, Optional.empty(), stats, 1);
        refused(() -> strike(JON, coast, BlowKind.HURT, 5, aldric), WITHOUT_HEALTH);
    }

    @Test
    void aBlowDoesNotSpoilWhatSomebodyIsWritingInTheSheet() {
        var version = creatureOf(goblin).version();
        strike(DM, coast, BlowKind.HURT, 5, goblin);
        states().put(campaign, coast, DM, goblin, Condition.PRONE, 1, Optional.empty());

        edit().numbers(campaign, coast, DM, goblin, Optional.of(20), Stats.UNKNOWN, version);

        assertThat(healthOf(goblin)).isEqualTo(new Health(20, 15, 0));
    }

    @Test
    void theDmCanLetThePlayersSeeMoreAtAnyMoment() {
        strike(DM, coast, BlowKind.HURT, 5, goblin);
        strike(DM, coast, BlowKind.HURT, 5, lia);
        table.told.clear();
        var show = new ShowHealth(table.desk, table.tokens, table.creatures, table.told::add);

        show.execute(campaign, DM, new HealthRules(HealthShown.BAR, HealthShown.WORD));
        show.execute(campaign, DM, new HealthRules(HealthShown.BAR, HealthShown.WORD));

        // Only the goblin is different for them. The DM already saw all of it.
        assertThat(table.heardBy(JON)).hasExactlyElementsOfTypes(TableChanged.class, TokenSeen.class);
        assertThat(table.heardBy(DM)).hasExactlyElementsOfTypes(TableChanged.class);
        assertThat(healthSeenBy(JON, goblin)).contains(new HealthSeen.Bar(75));
        assertThat(healthSeenBy(JON, lia)).contains(new HealthSeen.Word(Wounds.HURT));

        show.execute(campaign, DM, new HealthRules(HealthShown.NOTHING, HealthShown.NUMBERS));
        assertThat(healthSeenBy(JON, goblin)).isEmpty();
        assertThat(healthSeenBy(JON, lia)).contains(new HealthSeen.Numbers(new Health(28, 23, 0)));
        assertThat(healthSeenBy(LUCIA, lia)).contains(new HealthSeen.Numbers(new Health(28, 23, 0)));
    }

    /** With a number for each part, a gap would say that somebody else was there. */
    @Test
    void whatHappensAtOnceHasTheSameStamp() {
        var fireball = List.of(target(goblin, false), target(assassin, false), target(lia, false));
        strike().execute(campaign, coast, DM, BlowKind.HURT, 5, fireball);

        assertThat(table.heardBy(DM)).hasSize(3);
        assertThat(table.heardBy(JON))
                .hasSize(2)
                .extracting(news -> ((TokenSeen) news).stamp())
                .containsOnly(read(JON).stamp());
    }

    // What they do

    private void begin() {
        table.dice.next.add(10);
        run().join(campaign, coast, DM, List.of(aldric, lia, goblin));
        initiative().write(campaign, coast, DM, lia, 11);
        initiative().write(campaign, coast, DM, aldric, 5);
    }

    private RunCombat run() {
        return new RunCombat(table.desk, table.pieces, table.combats, table.dice);
    }

    private WriteInitiative initiative() {
        return new WriteInitiative(table.desk, table.pieces, table.tray);
    }

    private void pass(AccountId who, TokenId whose, int round) {
        new PassTurn(table.desk, table.pieces, table.dice)
                .execute(campaign, coast, who, Optional.ofNullable(whose), round);
    }

    private Strike strike() {
        return new Strike(table.desk, table.hits);
    }

    private static Target target(TokenId token, boolean half) {
        return new Target(new BlowId(UUID.randomUUID()), token, half);
    }

    private void strike(AccountId who, MapId map, BlowKind kind, int amount, TokenId token) {
        strike().execute(campaign, map, who, kind, amount, List.of(target(token, false)));
    }

    private ChangeStates states() {
        return new ChangeStates(table.desk, table.pieces);
    }

    private EditCreature edit() {
        return new EditCreature(table.desk, table.looks, table.pieces);
    }

    private void hide(TokenId id, boolean hidden) {
        new HideToken(table.desk, table.pieces)
                .execute(campaign, coast, DM, id, hidden, tokenOf(id).version());
    }

    private MapId addMap() {
        return new AddMap(table.seats, table.maps, table.images, CLOCK)
                .execute(campaign, DM, "La costa", GRID, new byte[0], new byte[0])
                .id();
    }

    private TokenId put(MapId map, Creature creature, boolean hidden) {
        var token = new NewToken(new TokenId(UUID.randomUUID()), creature, new Point(50, 50), 0, hidden);
        new PutToken(table.desk, table.looks, table.pieces, table.tokens, table.creatures)
                .execute(campaign, map, DM, token);
        return token.id();
    }

    private static Creature as(Creature creature, String name) {
        var other = Creatures.monster(creature.campaign(), name, 1, 0);
        return new Creature(
                creature.id(),
                creature.campaign(),
                other.look(),
                other.health(),
                other.stats(),
                List.of(),
                "",
                Optional.empty(),
                0);
    }

    // What there is, and what each one sees

    private Token tokenOf(TokenId id) {
        return table.tokens.find(id).orElseThrow();
    }

    private Creature creatureOf(TokenId id) {
        return tokenOf(id).creature();
    }

    private Health healthOf(TokenId id) {
        return creatureOf(id).health().orElseThrow();
    }

    private List<Condition> conditionsOf(TokenId id) {
        return creatureOf(id).states().stream().map(State::condition).toList();
    }

    private Optional<Integer> initiativeOf(TokenId id) {
        return table.combats.on(coast).orElseThrow().fighter(id).orElseThrow().initiative();
    }

    private SeenMap read(AccountId who) {
        return new ReadMap(table.desk, table.tables, table.tokens, table.drawings, table.walls, table.combats)
                .execute(campaign, coast, who);
    }

    private Optional<HealthSeen> healthSeenBy(AccountId who, TokenId id) {
        return read(who).tokens().stream()
                .filter(token -> token.id().equals(id))
                .findFirst()
                .orElseThrow()
                .creature()
                .health();
    }

    private Optional<SeenCombat> combatSeenBy(AccountId who) {
        return read(who).combat();
    }

    private String turnSeenBy(AccountId who) {
        var seen = combatSeenBy(who).orElseThrow();
        return seen.round() + ": "
                + seen.playing().map(id -> creatureOf(id).look().name()).orElse("nobody");
    }

    private static void refused(ThrowingCallable action, Reason reason) {
        assertThatExceptionOfType(RefusedException.class).isThrownBy(action).returns(reason, RefusedException::reason);
    }

    interface Action {
        void execute(CombatRulesTest test, AccountId who);
    }

    private static Arguments thing(String name, Action action) {
        return Arguments.of(name, action);
    }
}
