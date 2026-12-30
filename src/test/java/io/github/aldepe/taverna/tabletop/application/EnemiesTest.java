package io.github.aldepe.taverna.tabletop.application;

import static io.github.aldepe.taverna.tabletop.application.PlayTable.CLOCK;
import static io.github.aldepe.taverna.tabletop.application.PlayTable.DM;
import static io.github.aldepe.taverna.tabletop.application.PlayTable.JON;
import static io.github.aldepe.taverna.tabletop.application.PlayTable.STRANGER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Emblem;
import io.github.aldepe.taverna.shared.Enamel;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.Power;
import io.github.aldepe.taverna.shared.Power.Comeback;
import io.github.aldepe.taverna.shared.Power.PowerKind;
import io.github.aldepe.taverna.shared.Reason;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.tabletop.Battlefield.Newcomer;
import io.github.aldepe.taverna.tabletop.application.PlayTable.Campaigns;
import io.github.aldepe.taverna.tabletop.domain.Creature;
import io.github.aldepe.taverna.tabletop.domain.Creatures;
import io.github.aldepe.taverna.tabletop.domain.Grid;
import io.github.aldepe.taverna.tabletop.domain.GridKind;
import io.github.aldepe.taverna.tabletop.domain.Health;
import io.github.aldepe.taverna.tabletop.domain.Point;
import io.github.aldepe.taverna.tabletop.domain.SeenCreature;
import io.github.aldepe.taverna.tabletop.domain.Spent;
import io.github.aldepe.taverna.tabletop.domain.TableNews.TokenSeen;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import io.github.aldepe.taverna.tabletop.domain.Token;
import io.github.aldepe.taverna.tabletop.domain.TokenId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The ones who come from the catalogue: a dragon, which has a bit of everything, and some goblins. */
class EnemiesTest {

    private static final EntryId DRAGON = new EntryId(UUID.randomUUID());
    private static final EntryId GOBLIN = new EntryId(UUID.randomUUID());
    private static final List<Power> POWERS_OF_THE_DRAGON = List.of(
            new Power(PowerKind.FEATURE, "Resistencia legendaria", Comeback.DAY, 3, Optional.empty()),
            new Power(PowerKind.FEATURE, "Aliento de fuego", Comeback.RECHARGE, 1, Optional.of(5)),
            new Power(PowerKind.LEGENDARY_ACTIONS, "", Comeback.TURN, 3, Optional.empty()));

    private static final int RESISTANCE = 0;
    private static final int BREATH = 1;
    private static final int LEGENDARY = 2;

    private final PlayTable table = new PlayTable();
    private final CampaignId campaign = CampaignId.random();
    private MapId coast;

    @BeforeEach
    void aMapOnTheTable() {
        var grid = new Grid(GridKind.SQUARE, 100, new Point(0, 0), true, 1.5);
        coast = new AddMap(table.seats, table.maps, table.images, CLOCK)
                .execute(campaign, DM, "La costa", grid, new byte[0], new byte[0])
                .id();
        new ShowMap(table.desk, table.heldTokens, table.told::add, List.of()).execute(campaign, DM, Optional.of(coast));
        table.told.clear();
    }

    private static Newcomer dragon() {
        return newcomer("Dragón rojo joven", DRAGON, 178, POWERS_OF_THE_DRAGON);
    }

    private static Newcomer goblin(String name) {
        return newcomer(name, GOBLIN, 10, List.of());
    }

    private static Newcomer newcomer(String name, EntryId monster, int points, List<Power> powers) {
        return new Newcomer(
                UUID.randomUUID(),
                name,
                Optional.empty(),
                new Emblem("dragon-head", Enamel.RED),
                2,
                points,
                18,
                4,
                "12 m, trepar 12 m, volar 24 m",
                monster,
                powers,
                250,
                9999);
    }

    private void bring(AccountId who, boolean hidden, Newcomer... newcomers) {
        new BringNewcomers(table.desk, table.looks, table.pieces, table.tokens, table.creatures)
                .put(campaign, coast, who, List.of(newcomers), hidden);
    }

    private Creature creatureOf(Newcomer newcomer) {
        return tokenOf(newcomer).creature();
    }

    private Token tokenOf(Newcomer newcomer) {
        return table.tokens.find(new TokenId(newcomer.token())).orElseThrow();
    }

    private List<Integer> spentBy(Newcomer newcomer) {
        return creatureOf(newcomer).nature().orElseThrow().powers().stream()
                .map(Spent::used)
                .toList();
    }

    private void use(AccountId who, Newcomer newcomer, int power, int times) {
        new UsePower(table.desk, table.pieces)
                .execute(campaign, coast, who, new TokenId(newcomer.token()), power, times);
    }

    private static void refused(ThrowingCallable action, Reason reason) {
        assertThatThrownBy(action)
                .isInstanceOfSatisfying(
                        RefusedException.class,
                        refused -> assertThat(refused.reason()).isEqualTo(reason));
    }

    private List<SeenCreature> creaturesHeardBy(AccountId who) {
        return table.heardBy(who).stream()
                .filter(TokenSeen.class::isInstance)
                .map(news -> ((TokenSeen) news).token().creature())
                .toList();
    }

    @Test
    void eachOneArrivesWithItsNumbersAndNeverFallsOffTheMap() {
        var dragon = dragon();
        bring(DM, true, dragon);

        var creature = creatureOf(dragon);
        assertThat(creature.look().name()).isEqualTo("Dragón rojo joven");
        assertThat(creature.look().size()).isEqualTo(2);
        assertThat(creature.health()).contains(Health.full(178));
        assertThat(creature.stats().armorClass()).contains(18);
        assertThat(creature.stats().initiativeBonus()).isEqualTo(4);
        assertThat(creature.nature().orElseThrow().monster()).isEqualTo(DRAGON);
        assertThat(tokenOf(dragon).at()).isEqualTo(new Point(250, 1500));
        assertThat(tokenOf(dragon).hidden()).isTrue();
    }

    @Test
    void theOnesWhoAreAlikeAreCounted() {
        var alone = goblin("Jefe goblin");
        var first = goblin("Goblin");
        var second = goblin("Goblin");
        bring(DM, false, alone, first, second);
        assertThat(creatureOf(alone).look().name()).isEqualTo("Jefe goblin");
        assertThat(creatureOf(first).look().name()).isEqualTo("Goblin 1");
        assertThat(creatureOf(second).look().name()).isEqualTo("Goblin 2");

        // More of them arrive later, and one that was alone is not any more.
        var third = goblin("goblin");
        var another = goblin("Jefe goblin");
        bring(DM, false, third, another);
        assertThat(creatureOf(third).look().name()).isEqualTo("goblin 3");
        assertThat(creatureOf(another).look().name()).isEqualTo("Jefe goblin 2");
    }

    @Test
    void askingTwiceBringsThemOnlyOnce() {
        var goblin = goblin("Goblin");
        var other = goblin("Goblin");
        bring(DM, false, goblin, other);
        table.told.clear();

        bring(DM, false, goblin, other);

        assertThat(table.tokens.on(coast)).hasSize(2);
        assertThat(table.told).isEmpty();
    }

    @Test
    void onlyTheDmBringsThem() {
        refused(() -> bring(JON, false, goblin("Goblin")), Campaigns.ONLY_THE_DM);
        refused(() -> bring(STRANGER, false, goblin("Goblin")), Campaigns.NOT_FOUND);
        assertThat(table.tokens.on(coast)).isEmpty();
    }

    @Test
    void thePlayersSeeAMedalAndNothingElse() {
        bring(DM, true, dragon());
        assertThat(table.heardBy(JON)).isEmpty();

        bring(DM, false, goblin("Goblin"));

        assertThat(creaturesHeardBy(JON)).singleElement().satisfies(seen -> {
            assertThat(seen.look().name()).isEqualTo("Goblin");
            assertThat(seen.look().emblem()).isPresent();
            assertThat(seen.sheet()).isEmpty();
        });
        assertThat(creaturesHeardBy(DM)
                        .getLast()
                        .sheet()
                        .orElseThrow()
                        .secrets()
                        .orElseThrow()
                        .nature())
                .isPresent();
    }

    @Test
    void whatItHasSpentIsASecret() {
        var dragon = dragon();
        bring(DM, false, dragon);
        table.told.clear();

        refused(() -> use(JON, dragon, BREATH, 1), Campaigns.ONLY_THE_DM);
        use(DM, dragon, BREATH, 1);
        use(DM, dragon, RESISTANCE, 2);

        assertThat(spentBy(dragon)).containsExactly(2, 1, 0);
        assertThat(table.heardBy(JON)).isEmpty();
        assertThat(creaturesHeardBy(DM)).hasSize(2);
    }

    @Test
    void nobodyDoesMoreThanTheyCan() {
        var dragon = dragon();
        var goblin = goblin("Goblin");
        bring(DM, false, dragon, goblin);

        refused(() -> use(DM, dragon, BREATH, 2), TabletopProblem.POWER_NOT_VALID);
        refused(() -> use(DM, dragon, BREATH, -1), TabletopProblem.POWER_NOT_VALID);
        refused(() -> use(DM, dragon, 3, 1), TabletopProblem.POWER_NOT_VALID);
        refused(() -> use(DM, goblin, 0, 1), TabletopProblem.POWER_NOT_VALID);
    }

    @Test
    void whenItsTurnBeginsItGetsBackWhatItCan() {
        var dragon = dragon();
        bring(DM, false, dragon);
        var aldric = new TokenId(UUID.randomUUID());
        table.tokens.add(new Token(
                aldric,
                coast,
                add(Creatures.character(campaign, "Sir Aldric", JON, 44, 1)),
                new Point(50, 50),
                0,
                false,
                0));
        table.dice.next.add(10);
        new RunCombat(table.desk, table.pieces, table.combats, table.dice)
                .join(campaign, coast, DM, List.of(new TokenId(dragon.token()), aldric));
        new WriteInitiative(table.desk, table.pieces, table.dice).write(campaign, coast, DM, aldric, 20);

        pass(null, 0);
        use(DM, dragon, RESISTANCE, 1);
        use(DM, dragon, BREATH, 1);
        use(DM, dragon, LEGENDARY, 3);

        // The die is not enough for the breath, but it has its legendary actions again.
        table.dice.next.add(4);
        pass(aldric, 1);
        assertThat(spentBy(dragon)).containsExactly(1, 1, 0);
        assertThat(rolledFor(dragon)).contains(4);

        pass(new TokenId(dragon.token()), 1);
        table.dice.next.add(5);
        pass(aldric, 2);
        assertThat(spentBy(dragon)).containsExactly(1, 0, 0);
        assertThat(rolledFor(dragon)).contains(5);

        // The next time there is nothing to roll for.
        pass(new TokenId(dragon.token()), 2);
        pass(aldric, 3);
        assertThat(rolledFor(dragon)).isEmpty();
        assertThat(table.dice.next).isEmpty();
    }

    @Test
    void somebodyWhoFightsAloneAlsoGetsItBack() {
        var dragon = dragon();
        bring(DM, false, dragon);
        table.dice.next.add(10);
        var token = new TokenId(dragon.token());
        new RunCombat(table.desk, table.pieces, table.combats, table.dice).join(campaign, coast, DM, List.of(token));
        pass(null, 0);
        use(DM, dragon, LEGENDARY, 2);

        pass(token, 1);

        assertThat(spentBy(dragon)).containsExactly(0, 0, 0);
    }

    private Optional<Integer> rolledFor(Newcomer dragon) {
        return creatureOf(dragon).nature().orElseThrow().powers().get(BREATH).rolled();
    }

    private Creature add(Creature creature) {
        table.creatures.add(creature);
        return creature;
    }

    private void pass(TokenId whose, int round) {
        new PassTurn(table.desk, table.pieces, table.dice)
                .execute(campaign, coast, DM, Optional.ofNullable(whose), round);
    }
}
