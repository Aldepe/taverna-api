package io.github.aldepe.taverna.dice.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.Edge;
import io.github.aldepe.taverna.rulebook.Formula;
import io.github.aldepe.taverna.rulebook.Outcome;
import io.github.aldepe.taverna.rulebook.Portion;
import io.github.aldepe.taverna.rulebook.RollKind;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Enamel;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.RollId;
import io.github.aldepe.taverna.shared.Secrecy;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.shared.Viewer;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.IntUnaryOperator;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RollTest {

    private static final AccountId JON = AccountId.random();
    private static final Viewer ROLLER = new Viewer(JON, false);
    private static final Viewer COMPANION = new Viewer(AccountId.random(), false);
    private static final Viewer DM = new Viewer(AccountId.random(), true);

    /** Dice that already know what they are going to say. */
    private static IntUnaryOperator saying(int... values) {
        var next = IntStream.of(values).iterator();
        return sides -> next.nextInt();
    }

    private static RolledPiece rolled(String formula, int... values) {
        return RolledPiece.rolled("", Formula.parse(formula).orElseThrow(), saying(values));
    }

    private static Roll roll(RollKind kind, Secrecy secrecy, Optional<Aim> aim, RolledPiece... pieces) {
        return new Roll(
                new RollId(UUID.randomUUID()),
                CampaignId.random(),
                Optional.empty(),
                JON,
                Optional.empty(),
                "Sir Aldric",
                kind,
                "",
                "",
                List.of(pieces),
                Edge.NONE,
                secrecy,
                false,
                Enamel.RED,
                aim,
                Optional.of(new Against(Ability.DEXTERITY, 15, true)),
                Optional.empty(),
                Instant.EPOCH);
    }

    @Test
    void onlyTheBestOnesCountAndTheOthersAreStillOnTheTable() {
        var advantage = rolled("2d20kh1+5", 7, 18);
        assertThat(advantage.sum()).isEqualTo(18);
        assertThat(advantage.total()).isEqualTo(23);
        assertThat(advantage.dice()).extracting(Die::kept).containsExactly(false, true);

        assertThat(rolled("2d20kl1", 7, 18).total()).isEqualTo(7);
        assertThat(rolled("4d6dl1", 3, 3, 6, 1).total()).isEqualTo(12);
        assertThat(rolled("2d6kh1", 4, 4).dice()).filteredOn(Die::kept).hasSize(1);
        assertThat(rolled("1d8-1d4+2", 6, 3).total()).isEqualTo(5);
    }

    @Test
    void withRealDiceThereIsOnlyTheSum() {
        var fire = RolledPiece.byHand("fuego", Formula.parse("8d6+2").orElseThrow(), 30);
        assertThat(fire.total()).isEqualTo(32);
        assertThat(fire.dice()).isEmpty();
        assertThatThrownBy(() -> RolledPiece.byHand("", Formula.parse("8d6").orElseThrow(), 49))
                .isInstanceOf(RefusedException.class);
        assertThatThrownBy(() -> RolledPiece.byHand("", Formula.parse("8d6").orElseThrow(), 7))
                .isInstanceOf(RefusedException.class);

        // A twenty is a twenty, also when somebody has written it.
        var attack = RolledPiece.byHand("", Formula.d20(Edge.ADVANTAGE, 7), 20);
        assertThat(roll(RollKind.ATTACK, Secrecy.EVERYBODY, Optional.empty(), attack)
                        .natural())
                .contains(20);
    }

    @ParameterizedTest
    @CsvSource({
        "14, 21, 16, 20, HIT",
        "9, 16, 16, 20, HIT",
        "8, 15, 16, 20, MISS",
        "20, 21, 30, 20, CRITICAL",
        "19, 26, 30, 19, CRITICAL",
        "1, 25, 10, 20, FUMBLE"
    })
    void theArmourClassDecides(int natural, int total, int armor, int criticalFrom, Outcome outcome) {
        assertThat(Outcome.of(natural, total, armor, criticalFrom)).isEqualTo(outcome);
    }

    @Test
    void theDamageOfSeveralTypesIsOnlyOneRoll() {
        var blow = roll(
                RollKind.DAMAGE,
                Secrecy.EVERYBODY,
                Optional.empty(),
                RolledPiece.rolled("cortante", Formula.parse("1d8+4").orElseThrow(), saying(6)),
                RolledPiece.rolled("radiante", Formula.parse("2d8").orElseThrow(), saying(3, 8)));

        assertThat(blow.total()).isEqualTo(21);
        assertThat(blow.natural()).as("there is no die of twenty in it").isEmpty();
    }

    @Test
    void whoeverRollsBlindDoesNotKnowWhatHasComeOut() {
        var blind = roll(RollKind.SKILL, Secrecy.BLIND, Optional.empty(), rolled("1d20+3", 17));

        assertThat(blind.seenBy(COMPANION)).isEmpty();
        assertThat(blind.seenBy(DM).orElseThrow().total()).contains(20);
        assertThat(blind.seenBy(ROLLER)).hasValueSatisfying(seen -> {
            assertThat(seen.covered()).isTrue();
            assertThat(seen.formulas()).containsExactly("1d20+3");
            assertThat(seen.pieces()).isEmpty();
            assertThat(seen.total()).isEmpty();
            assertThat(seen.natural()).isEmpty();
            assertThat(seen.against()).isEmpty();
        });
    }

    @Test
    void whatTheDmRollsInSecretHasNotHappened() {
        var secret = roll(RollKind.FREE, Secrecy.ONLY_DM, Optional.empty(), rolled("1d20", 17));

        assertThat(secret.seenBy(DM)).isPresent();
        assertThat(secret.seenBy(COMPANION)).isEmpty();
    }

    @Test
    void howHardItIsToResistSomethingIsNotForTheOthers() {
        var aim = Optional.of(new Aim(new TokenId(UUID.randomUUID()), "Goblin", Optional.empty(), Optional.empty()));
        var blow = roll(RollKind.DAMAGE, Secrecy.EVERYBODY, aim, rolled("8d6", 1, 2, 3, 4, 5, 6, 1, 2))
                .settled(Portion.HALF);

        assertThat(blow.seenBy(ROLLER).orElseThrow().against()).isPresent();
        assertThat(blow.seenBy(DM).orElseThrow().aim().orElseThrow().portion()).contains(Portion.HALF);
        assertThat(blow.seenBy(COMPANION)).hasValueSatisfying(seen -> {
            assertThat(seen.total()).contains(24);
            assertThat(seen.against()).isEmpty();
            assertThat(seen.settled()).isTrue();
            assertThat(seen.aim().orElseThrow().portion()).isEmpty();
        });
    }

    @Test
    void halfIsRoundedDown() {
        assertThat(Portion.HALF.of(21)).isEqualTo(10);
        assertThat(Portion.ALL.of(21)).isEqualTo(21);
        assertThat(Portion.NOTHING.of(21)).isZero();
    }
}
