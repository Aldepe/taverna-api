package io.github.aldepe.taverna.tabletop.application;

import static io.github.aldepe.taverna.archive.NoTrash.NO_TRASH;
import static io.github.aldepe.taverna.tabletop.application.PlayTable.CLOCK;
import static io.github.aldepe.taverna.tabletop.application.PlayTable.DM;
import static io.github.aldepe.taverna.tabletop.application.PlayTable.JON;
import static io.github.aldepe.taverna.tabletop.application.PlayTable.LUCIA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.aldepe.taverna.dice.DiceTray.Pending;
import io.github.aldepe.taverna.dice.DiceTray.Piece;
import io.github.aldepe.taverna.dice.DiceTray.Purpose;
import io.github.aldepe.taverna.dice.DiceTray.Throw;
import io.github.aldepe.taverna.rulebook.Edge;
import io.github.aldepe.taverna.rulebook.Formula;
import io.github.aldepe.taverna.rulebook.Portion;
import io.github.aldepe.taverna.rulebook.RollKind;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.Emblem;
import io.github.aldepe.taverna.shared.Enamel;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.Reason;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.RollId;
import io.github.aldepe.taverna.shared.Secrecy;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.shared.Viewer;
import io.github.aldepe.taverna.tabletop.Figures.Appearance;
import io.github.aldepe.taverna.tabletop.Figures.Companion;
import io.github.aldepe.taverna.tabletop.Figures.Numbers;
import io.github.aldepe.taverna.tabletop.Figures.Points;
import io.github.aldepe.taverna.tabletop.Figures.Update;
import io.github.aldepe.taverna.tabletop.application.PutToken.NewToken;
import io.github.aldepe.taverna.tabletop.application.RollForToken.Question;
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
import io.github.aldepe.taverna.tabletop.domain.Point;
import io.github.aldepe.taverna.tabletop.domain.TableNews.CharacterGone;
import io.github.aldepe.taverna.tabletop.domain.TableNews.CharacterSeen;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import io.github.aldepe.taverna.tabletop.domain.Wounds;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The characters with a sheet behind them, and what is rolled for the ones that do not have one. */
class CharactersTest {

    private static final Appearance ALDRIC =
            new Appearance("Sir Aldric", Optional.empty(), Optional.of(new Emblem("winged-sword", Enamel.GOLD)), 1);
    private static final Numbers NUMBERS = new Numbers(44, 19, 0, "9 m", 0);

    private static final Grid GRID = new Grid(GridKind.SQUARE, 10, new Point(0, 0), true, 1.5);

    private final CampaignId campaign = CampaignId.random();
    private final CreatureId aldric = new CreatureId(UUID.randomUUID());
    private final PlayTable table = new PlayTable();
    private final LendFigures figures =
            new LendFigures(table.desk, table.looks, table.pieces, table.creatures, table.tokens, table.combats);
    private final CareForCharacter care = new CareForCharacter(table.desk, table.pieces, table.hits);
    private final RollForToken rolls = new RollForToken(table.desk, table.tokens, table.hits, table.tray);

    private MapId coast;

    @BeforeEach
    void aldricHasASheet() {
        coast = new AddMap(table.seats, table.maps, table.images, CLOCK)
                .execute(campaign, DM, "La costa", GRID, new byte[0], new byte[0])
                .id();
        new ShowMap(table.desk, table.heldTokens, table.told::add, List.of()).execute(campaign, DM, Optional.of(coast));
        write(NUMBERS);
    }

    private static void refused(ThrowingCallable action, Reason reason) {
        assertThatThrownBy(action)
                .isInstanceOfSatisfying(
                        RefusedException.class,
                        refusal -> assertThat(refusal.reason()).isEqualTo(reason));
    }

    private TokenId put(Creature creature, boolean hidden) {
        var token = new NewToken(new TokenId(UUID.randomUUID()), creature, new Point(50, 50), 0, hidden);
        new PutToken(table.desk, table.looks, table.pieces, table.tokens, table.creatures)
                .execute(campaign, coast, DM, token);
        return token.id();
    }

    private void write(Numbers numbers) {
        figures.write(campaign, JON, aldric, Optional.of(JON), new Update(ALDRIC, numbers));
    }

    private Creature creature(CreatureId id) {
        return table.creatures.find(id).orElseThrow();
    }

    private Creature on(TokenId id) {
        return table.tokens.find(id).orElseThrow().creature();
    }

    private HealthSeen lastHealthSeenBy(AccountId who) {
        return ((CharacterSeen) table.heardOfTheCharactersBy(who).getLast())
                .character()
                .health()
                .orElseThrow();
    }

    @Test
    void theirCompanionsKnowThemAlsoWithoutAMap() {
        assertThat(table.heardOfTheCharactersBy(LUCIA)).hasSize(1);
        assertThat(lastHealthSeenBy(LUCIA)).isEqualTo(new HealthSeen.Word(Wounds.UNHURT));
        assertThat(lastHealthSeenBy(JON)).isEqualTo(new HealthSeen.Numbers(Health.full(44)));

        care.strike(campaign, JON, aldric, new BlowId(UUID.randomUUID()), BlowKind.HURT, 30);

        assertThat(lastHealthSeenBy(LUCIA)).isEqualTo(new HealthSeen.Word(Wounds.BLOODIED));
        assertThat(new ListCharacters(table.seats, table.tables, table.creatures)
                        .execute(campaign, LUCIA)
                        .characters())
                .singleElement()
                .satisfies(seen -> assertThat(seen.health()).contains(new HealthSeen.Word(Wounds.BLOODIED)))
                .satisfies(seen -> assertThat(seen.sheet()).isEmpty());
        assertThat(table.sheets.changes).singleElement().satisfies(change -> {
            assertThat(change.hurt()).isTrue();
            assertThat(change.after().points()).contains(new Points(44, 14, 0));
        });
    }

    @Test
    void nobodyTouchesTheCharacterOfSomebodyElse() {
        var blow = new BlowId(UUID.randomUUID());
        refused(
                () -> care.strike(campaign, LUCIA, aldric, blow, BlowKind.HURT, 1),
                TabletopProblem.CHARACTER_NOT_FOUND);
        refused(() -> care.put(campaign, LUCIA, aldric, Condition.PRONE, 1), TabletopProblem.CHARACTER_NOT_FOUND);
        refused(() -> care.takeAway(campaign, LUCIA, aldric, Condition.PRONE), TabletopProblem.CHARACTER_NOT_FOUND);
        care.strike(campaign, JON, aldric, blow, BlowKind.HURT, 1);
        refused(() -> care.undo(campaign, LUCIA, aldric, blow), TabletopProblem.CHARACTER_NOT_FOUND);
        // A monster is not a character, and from here it does not exist either.
        var goblin = on(put(Creatures.monster(campaign, "Goblin", 7, 2), false));
        refused(
                () -> care.strike(campaign, DM, goblin.id(), new BlowId(UUID.randomUUID()), BlowKind.HURT, 1),
                TabletopProblem.CHARACTER_NOT_FOUND);
        assertThat(creature(aldric).health()).contains(new Health(44, 43, 0));
    }

    @Test
    void theNumbersOfASheetAreOnlyChangedInTheSheet() {
        var token = put(creature(aldric), false);
        var version = creature(aldric).version();
        var edit = new EditCreature(table.desk, table.looks, table.pieces);

        refused(
                () -> edit.numbers(
                        campaign,
                        coast,
                        JON,
                        token,
                        Optional.of(99),
                        creature(aldric).stats(),
                        version),
                TabletopProblem.HAS_A_SHEET);
    }

    @Test
    void goingUpALevelAlsoGivesThePointsOfThatLevel() {
        care.strike(campaign, JON, aldric, new BlowId(UUID.randomUUID()), BlowKind.HURT, 30);
        table.sheets.changes.clear();

        write(new Numbers(52, 19, 0, "9 m", 0));
        assertThat(creature(aldric).health()).contains(new Health(52, 22, 0));

        write(new Numbers(20, 19, 0, "9 m", 0));
        assertThat(creature(aldric).health()).contains(new Health(20, 20, 0));
        assertThat(table.sheets.changes)
                .as("the sheet already knows what it has done")
                .isEmpty();
    }

    @Test
    void aLongRestGivesEverythingBackAndMostOfTheStates() {
        care.strike(campaign, JON, aldric, new BlowId(UUID.randomUUID()), BlowKind.HURT, 30);
        care.strike(campaign, JON, aldric, new BlowId(UUID.randomUUID()), BlowKind.TEMPORARY, 5);
        care.put(campaign, JON, aldric, Condition.EXHAUSTION, 2);
        care.put(campaign, JON, aldric, Condition.POISONED, 1);

        figures.restore(campaign, JON, aldric);

        assertThat(creature(aldric).health()).contains(Health.full(44));
        assertThat(creature(aldric).exhaustion()).isEqualTo(1);
        assertThat(creature(aldric).states()).hasSize(2);
        figures.restore(campaign, JON, aldric);
        assertThat(creature(aldric).states())
                .extracting(state -> state.condition())
                .containsExactly(Condition.POISONED);
    }

    @Test
    void someNumbersOfTheSheetDependOnTheirStates() {
        care.put(campaign, DM, aldric, Condition.EXHAUSTION, 1);
        assertThat(creature(aldric).stats().speed()).isEqualTo("7,5 m");
        care.takeAway(campaign, JON, aldric, Condition.EXHAUSTION);
        assertThat(creature(aldric).stats().speed()).isEqualTo("9 m");
    }

    @Test
    void theSheetGetsToKnowThatTheirTurnBegins() {
        var knight = put(creature(aldric), false);
        var goblin = put(Creatures.monster(campaign, "Trasgo", 20, 2), false);
        table.dice.next.add(1);
        new RunCombat(table.desk, table.pieces, table.combats, table.dice)
                .join(campaign, coast, DM, List.of(knight, goblin));
        figures.beginAt(campaign, JON, aldric, 1);

        pass(Optional.empty(), 0);
        assertThat(table.sheets.ready).as("a new fight begins for everybody").containsExactly("Sir Aldric");
        pass(Optional.of(goblin), 1);
        assertThat(table.sheets.ready).as("and then it is their turn").hasSize(2);
        pass(Optional.of(knight), 1);
        pass(Optional.of(knight), 1);
        assertThat(table.sheets.ready)
                .as("it has ended, and nobody can end it twice")
                .hasSize(2);
    }

    private void pass(Optional<TokenId> whose, int round) {
        new PassTurn(table.desk, table.pieces, table.dice).execute(campaign, coast, DM, whose, round);
    }

    @Test
    void temporaryPointsAreOnlyTakenWhenTheyAreBetter() {
        figures.protect(campaign, JON, aldric, 8);
        figures.protect(campaign, JON, aldric, 5);
        assertThat(creature(aldric).health()).contains(new Health(44, 44, 8));
    }

    @Test
    void withASheetItStaysAlsoWhenItsPlayerLeaves() {
        var token = put(creature(aldric), false);
        new LeaveTokensBehind(table.desk, table.pieces, table.creatures, table.fogs).left(campaign, JON);
        new RemoveToken(table.desk, table.pieces).execute(campaign, coast, DM, token);

        // In the database it is the same rule.
        assertThat(creature(aldric).look().owner()).isEmpty();
        assertThat(creature(aldric).isCharacter()).isTrue();
    }

    @Test
    void whenItIsDeletedItsSheetGoesToo() {
        put(creature(aldric), false);
        table.told.clear();

        new DeleteCharacter(table.desk, table.pieces, table.creatures, NO_TRASH).execute(campaign, DM, aldric);

        assertThat(table.sheets.gone)
                .singleElement()
                .satisfies(it -> assertThat(it.id()).isEqualTo(aldric));
        assertThat(table.heardOfTheCharactersBy(LUCIA)).hasOnlyElementsOfTypes(CharacterGone.class);
        assertThat(table.tokens.of(aldric)).isEmpty();
    }

    @Test
    void theirInitiativeGoesToTheCombatOnlyOnce() {
        var token = put(creature(aldric), false);
        new RunCombat(table.desk, table.pieces, table.combats, table.dice).join(campaign, coast, DM, List.of(token));

        figures.beginAt(campaign, JON, aldric, 17);
        figures.beginAt(campaign, JON, aldric, 3);

        assertThat(table.combats
                        .on(coast)
                        .orElseThrow()
                        .fighter(token)
                        .orElseThrow()
                        .initiative())
                .contains(17);
    }

    @Test
    void nobodyAimsAtWhoeverTheyCannotSee() {
        var goblin = put(Creatures.monster(campaign, "Goblin", 7, 2), false);
        var assassin = put(Creatures.monster(campaign, "Asesino", 78, 3), true);

        assertThat(figures.target(campaign, JON, goblin).name()).isEqualTo("Goblin");
        refused(() -> figures.target(campaign, JON, assassin), TabletopProblem.TOKEN_NOT_FOUND);
        assertThat(figures.target(campaign, DM, assassin).name()).isEqualTo("Asesino");
        new ShowMap(table.desk, table.heldTokens, table.told::add, List.of()).execute(campaign, DM, Optional.empty());
        refused(() -> figures.target(campaign, JON, goblin), TabletopProblem.MAP_NOT_FOUND);
    }

    @Test
    void whoeverComesWithThemAppearsAtTheirSide() {
        var knight = put(creature(aldric), true);
        var owl = new CreatureId(UUID.randomUUID());
        var numbers = new Companion(
                "Búho",
                new Emblem("owl", Enamel.BROWN),
                0.5,
                1,
                11,
                1,
                "1,5 m, volar 18 m",
                36,
                new EntryId(UUID.randomUUID()),
                List.of());

        figures.bring(campaign, JON, aldric, owl, numbers);
        figures.bring(campaign, JON, aldric, owl, numbers);

        assertThat(table.tokens.of(owl)).singleElement().satisfies(token -> {
            assertThat(token.hidden()).as("it would give them away").isTrue();
            assertThat(token.creature().belongsTo(JON)).isTrue();
            assertThat(token.at())
                    .isNotEqualTo(table.tokens.find(knight).orElseThrow().at());
        });
        // What it fights with is still a secret of the DM on the table.
        assertThat(creature(owl)
                        .seenBy(new Viewer(JON, false), HealthRules.USUAL)
                        .sheet()
                        .orElseThrow()
                        .secrets())
                .isEmpty();
    }

    private static Question attack(TokenId target, boolean secret) {
        return new Question(
                new RollId(UUID.randomUUID()),
                new Purpose(RollKind.ATTACK, "", "Cimitarra"),
                List.of(new Piece("", Formula.d20(Edge.NONE, 4))),
                Edge.NONE,
                secret,
                List.of(),
                Optional.of(target),
                Optional.empty());
    }

    private Throw lastThrow() {
        return List.copyOf(table.tray.thrown.values()).getLast();
    }

    @Test
    void theDmRollsForTheMonsters() {
        var knight = put(creature(aldric), false);
        var goblin = put(Creatures.monster(campaign, "Goblin", 7, 2), false);
        var assassin = put(Creatures.monster(campaign, "Asesino", 78, 3), true);
        table.dice.next.addAll(List.of(10, 10, 10));

        rolls.execute(campaign, coast, DM, goblin, attack(knight, false));
        assertThat(lastThrow().name()).isEqualTo("Goblin");
        assertThat(lastThrow().aim()).hasValueSatisfying(aim -> {
            assertThat(aim.name()).isEqualTo("Sir Aldric");
            assertThat(aim.armorClass()).contains(19);
        });
        assertThat(lastThrow().secrecy()).isEqualTo(Secrecy.EVERYBODY);

        // The dice of somebody hidden can be seen, and who they are cannot.
        rolls.execute(campaign, coast, DM, assassin, attack(knight, false));
        assertThat(lastThrow().name()).isEmpty();
        assertThat(lastThrow().creature()).isEmpty();
        rolls.execute(campaign, coast, DM, assassin, attack(knight, true));
        assertThat(lastThrow().secrecy()).isEqualTo(Secrecy.ONLY_DM);

        refused(
                () -> rolls.execute(campaign, coast, JON, goblin, attack(knight, false)),
                TabletopProblem.NOT_YOUR_TOKEN);
        refused(
                () -> rolls.execute(campaign, coast, JON, assassin, attack(knight, false)),
                TabletopProblem.TOKEN_NOT_FOUND);
        refused(
                () -> rolls.execute(campaign, coast, JON, knight, attack(assassin, false)),
                TabletopProblem.TOKEN_NOT_FOUND);
        refused(
                () -> rolls.execute(campaign, coast, JON, knight, attack(goblin, true)),
                TabletopProblem.NOT_YOUR_TOKEN);
    }

    @Test
    void theDamageWaitsForSomebodyToSayHowMuchOfIt() {
        var goblin = put(Creatures.monster(campaign, "Goblin", 20, 2), false);
        var roll = new RollId(UUID.randomUUID());
        table.tray.waiting.put(roll, new Pending(RollKind.DAMAGE, 9, goblin));

        refused(() -> rolls.settle(campaign, JON, roll, Portion.ALL), TabletopProblem.NOT_YOUR_TOKEN);
        rolls.settle(campaign, DM, roll, Portion.HALF);
        rolls.settle(campaign, DM, roll, Portion.ALL);

        assertThat(on(goblin).health()).contains(new Health(20, 16, 0));
        assertThat(table.tray.settled).containsEntry(roll, Portion.HALF);
        // It is a blow like any other.
        new Strike(table.desk, table.hits).undo(campaign, coast, DM, List.of(new BlowId(roll.value())));
        assertThat(on(goblin).health()).contains(Health.full(20));

        var nothing = new RollId(UUID.randomUUID());
        table.tray.waiting.put(nothing, new Pending(RollKind.DAMAGE, 9, goblin));
        rolls.settle(campaign, DM, nothing, Portion.NOTHING);
        assertThat(on(goblin).health()).contains(Health.full(20));
        assertThat(table.tray.settled).containsEntry(nothing, Portion.NOTHING);
    }

    @Test
    void eachPlayerCanTakeWhatIsForTheirCharacter() {
        var knight = put(creature(aldric), false);
        care.strike(campaign, JON, aldric, new BlowId(UUID.randomUUID()), BlowKind.HURT, 20);
        var cure = new RollId(UUID.randomUUID());
        table.tray.waiting.put(cure, new Pending(RollKind.HEALING, 9, knight));

        refused(() -> rolls.settle(campaign, LUCIA, cure, Portion.ALL), TabletopProblem.NOT_YOUR_TOKEN);
        rolls.settle(campaign, JON, cure, Portion.ALL);

        assertThat(creature(aldric).health()).contains(new Health(44, 33, 0));
    }
}
