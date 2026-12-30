package io.github.aldepe.taverna.tabletop.domain;

import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.HEALTH_NOT_VALID;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.NUMBERS_NOT_VALID;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.STATE_NOT_VALID;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.WITHOUT_HEALTH;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Viewer;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class HealthTest {

    private static final AccountId JON = AccountId.random();
    private static final CampaignId CAMPAIGN = CampaignId.random();
    private static final Viewer DM = new Viewer(AccountId.random(), true);

    private final Creature goblin = Creatures.monster(CAMPAIGN, "Trasgo", 20, 2);
    private final Creature aldric = Creatures.character(CAMPAIGN, "Sir Aldric", JON, 44, 1);

    @ParameterizedTest
    @CsvSource({
        // Points, temporary ones, a blow and what is left of each.
        "20, 0, 8, 12, 0",
        "20, 5, 8, 17, 0",
        "20, 5, 3, 20, 2",
        "6, 0, 50, 0, 0",
        "6, 5, 9999, 0, 0",
        "20, 0, 0, 20, 0"
    })
    void theTemporaryPointsAreLostFirst(int current, int temporary, int blow, int left, int temporaryLeft) {
        assertThat(new Health(20, current, temporary).hurt(blow)).isEqualTo(new Health(20, left, temporaryLeft));
    }

    @Test
    void aCureNeitherPassesTheMaximumNorBringsBackTheTemporaryPoints() {
        assertThat(new Health(20, 5, 3).healed(4)).isEqualTo(new Health(20, 9, 3));
        assertThat(new Health(20, 5, 3).healed(400)).isEqualTo(new Health(20, 20, 3));
        assertThat(new Health(20, 5, 3).protectedBy(7)).isEqualTo(new Health(20, 5, 7));
    }

    @Test
    void whoeverWasUnhurtStillIsWithAnotherMaximum() {
        assertThat(Health.full(20).upTo(30)).isEqualTo(Health.full(30));
        assertThat(new Health(20, 12, 0).upTo(30)).isEqualTo(new Health(30, 12, 0));
        assertThat(new Health(20, 12, 0).upTo(10)).isEqualTo(Health.full(10));
    }

    @ParameterizedTest
    @CsvSource({"0, 0, 0", "20, 21, 0", "20, -1, 0", "20, 5, -1", "10000, 5, 0", "20, 5, 10000"})
    void thereAreNoStrangePoints(int max, int current, int temporary) {
        refused(() -> new Health(max, current, temporary), HEALTH_NOT_VALID);
    }

    @ParameterizedTest
    @CsvSource({
        "44, UNHURT, 100",
        "43, HURT, 95",
        "23, HURT, 55",
        "22, BLOODIED, 50",
        "9, BLOODIED, 25",
        "8, ALMOST_DOWN, 20",
        "1, ALMOST_DOWN, 5",
        "0, DOWN, 0"
    })
    void aWordAndABarDoNotSayTheNumber(int current, Wounds word, int part) {
        var health = new Health(44, current, 5);

        assertThat(HealthShown.WORD.of(health)).contains(new HealthSeen.Word(word));
        assertThat(HealthShown.BAR.of(health)).contains(new HealthSeen.Bar(part));
        assertThat(HealthShown.NOTHING.of(health)).isEmpty();
        assertThat(HealthShown.NUMBERS.of(health)).contains(new HealthSeen.Numbers(health));
    }

    @Test
    void undoingABlowGivesBackWhatItTookAndNotWhatWasAskedFor() {
        var weak = strike(goblin, BlowKind.HURT, 13).creature();
        var struck = strike(weak, BlowKind.HURT, 50);
        assertThat(struck.creature().health()).contains(new Health(20, 0, 0));
        assertThat(struck.blow().amount()).isEqualTo(50);

        assertThat(struck.creature().without(struck.blow()).health()).contains(new Health(20, 7, 0));

        // What came later stays.
        var cured = strike(struck.creature(), BlowKind.HEAL, 4).creature();
        assertThat(cured.without(struck.blow()).health()).contains(new Health(20, 11, 0));
    }

    @Test
    void undoingAlsoGivesBackTheTemporaryPoints() {
        var blessed = strike(goblin, BlowKind.TEMPORARY, 5);
        var struck = strike(blessed.creature(), BlowKind.HURT, 8);

        assertThat(struck.creature().without(struck.blow())).isEqualTo(blessed.creature());
        assertThat(blessed.creature().without(blessed.blow())).isEqualTo(goblin);
    }

    @Test
    void nobodyHurtsWhoeverHasNoPointsWrittenDown() {
        var chest = goblin.withNumbers(Optional.empty(), Stats.UNKNOWN);

        refused(() -> strike(chest, BlowKind.HURT, 3), WITHOUT_HEALTH);
        refused(() -> strike(goblin, BlowKind.HURT, -3), HEALTH_NOT_VALID);
        refused(() -> strike(goblin, BlowKind.HEAL, 10_000), HEALTH_NOT_VALID);
    }

    @Test
    void theHealthIsOnlySeenAsMuchAsTheDmWants() {
        var jon = new Viewer(JON, false);
        var lucia = new Viewer(AccountId.random(), false);
        var rules = new HealthRules(HealthShown.BAR, HealthShown.WORD);

        assertThat(goblin.howItIsShownTo(DM, rules)).isEqualTo(HealthShown.NUMBERS);
        assertThat(goblin.howItIsShownTo(jon, rules)).isEqualTo(HealthShown.BAR);
        assertThat(goblin.showingHealth(Optional.of(HealthShown.NOTHING)).howItIsShownTo(jon, rules))
                .isEqualTo(HealthShown.NOTHING);
        assertThat(aldric.howItIsShownTo(jon, rules)).isEqualTo(HealthShown.NUMBERS);
        assertThat(aldric.howItIsShownTo(lucia, rules)).isEqualTo(HealthShown.WORD);
        // Not even its own rule keeps it from whoever plays with it.
        assertThat(aldric.showingHealth(Optional.of(HealthShown.NOTHING)).howItIsShownTo(jon, rules))
                .isEqualTo(HealthShown.NUMBERS);
    }

    @Test
    void theSheetIsForWhoeverPlaysWithItAndTheNotesAreOnlyForTheDm() {
        var secret = aldric.withNotes("Es el hijo perdido del rey");
        var jon = new Viewer(JON, false);
        var lucia = new Viewer(AccountId.random(), false);

        assertThat(secret.seenBy(lucia, HealthRules.USUAL).sheet()).isEmpty();
        assertThat(secret.seenBy(jon, HealthRules.USUAL).sheet().orElseThrow()).satisfies(sheet -> {
            assertThat(sheet.stats().armorClass()).contains(12);
            assertThat(sheet.secrets()).isEmpty();
        });
        assertThat(secret.seenBy(DM, HealthRules.USUAL).sheet().orElseThrow().secrets())
                .contains(new SeenCreature.Secrets("Es el hijo perdido del rey", Optional.empty(), Optional.empty()));
    }

    @ParameterizedTest
    @CsvSource({"-1, 0", "100, 0", "12, 51", "12, -51", "12, -2147483648"})
    void theOtherNumbersHaveToMakeSense(int armorClass, int bonus) {
        refused(() -> new Stats(Optional.of(armorClass), bonus, "9 m"), NUMBERS_NOT_VALID);
        refused(() -> new Stats(Optional.empty(), 0, "x".repeat(121)), NUMBERS_NOT_VALID);
        assertThat(new Stats(Optional.empty(), 0, "  ").speed()).isEmpty();
    }

    @Test
    void somebodyIsOnlyOnceUnderEachCondition() {
        var tired = aldric.under(new State(Condition.EXHAUSTION, 1, Optional.empty()))
                .under(new State(Condition.PRONE, 1, Optional.empty()))
                .under(new State(Condition.EXHAUSTION, 3, Optional.empty()));

        assertThat(tired.states())
                .containsExactly(
                        new State(Condition.PRONE, 1, Optional.empty()),
                        new State(Condition.EXHAUSTION, 3, Optional.empty()));
        assertThat(tired.freeOf(Condition.PRONE).states())
                .extracting(State::condition)
                .containsExactly(Condition.EXHAUSTION);
        refused(() -> new State(Condition.PRONE, 2, Optional.empty()), STATE_NOT_VALID);
        refused(() -> new State(Condition.EXHAUSTION, 7, Optional.empty()), STATE_NOT_VALID);
        refused(() -> new State(Condition.EXHAUSTION, 0, Optional.empty()), STATE_NOT_VALID);
    }

    @ParameterizedTest
    @CsvSource({"Trasgo 1, Trasgo", "Trasgo 12, Trasgo", "Trasgo, Trasgo", "R2 D2, R2 D2", "Orco  3, Orco"})
    void theNumberAtTheEndIsOnlyToTellThemApart(String name, String kind) {
        assertThat(new Look(name, Optional.empty(), 1, Optional.empty()).kind()).isEqualTo(kind);
    }

    private static Creature.Struck strike(Creature creature, BlowKind kind, int amount) {
        return creature.struck(new BlowId(UUID.randomUUID()), kind, amount, JON, Instant.EPOCH);
    }

    private static void refused(ThrowingCallable action, TabletopProblem reason) {
        assertThatExceptionOfType(RefusedException.class).isThrownBy(action).returns(reason, RefusedException::reason);
    }
}
