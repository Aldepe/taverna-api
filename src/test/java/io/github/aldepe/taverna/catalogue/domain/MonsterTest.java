package io.github.aldepe.taverna.catalogue.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.aldepe.taverna.catalogue.domain.Monster.LegendaryUses;
import io.github.aldepe.taverna.catalogue.domain.Monster.Section;
import io.github.aldepe.taverna.shared.Power;
import io.github.aldepe.taverna.shared.Power.Comeback;
import io.github.aldepe.taverna.shared.Power.PowerKind;
import io.github.aldepe.taverna.shared.RefusedException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class MonsterTest {

    private static final Uses THREE_A_DAY = new Uses(UsesPer.DAY, 3, Optional.of(4), Optional.empty());
    private static final Uses WITH_A_DIE = new Uses(UsesPer.RECHARGE, 1, Optional.empty(), Optional.of(5));

    private static Feature feature(String name, String text) {
        return new Feature(name, Optional.empty(), text);
    }

    @ParameterizedTest
    @CsvSource({"0,0", "1/8,0.125", "1/4,0.25", "1/2,0.5", "1,1", "17,17", "30,30"})
    void theWeakestOnesHaveAFraction(String text, double value) {
        assertThat(new Challenge(text).value()).isEqualTo(value);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "31", "1/3", "-1", "01", "dos"})
    void thereAreNoOtherChallenges(String text) {
        assertThatThrownBy(() -> new Challenge(text)).isInstanceOf(RefusedException.class);
    }

    @Test
    void whatCanBeUsedAFewTimesIsCounted() {
        var dragon = Monsters.with(Map.of(
                Section.TRAITS, List.of(new Feature("Resistencia legendaria", Optional.of(THREE_A_DAY), "…")),
                Section.ACTIONS,
                        List.of(
                                feature("Desgarro", "*Tirada de ataque cuerpo a cuerpo:* +14."),
                                new Feature("Aliento de fuego", Optional.of(WITH_A_DIE), "…"))));

        assertThat(dragon.powers(false))
                .containsExactly(
                        new Power(PowerKind.FEATURE, "Resistencia legendaria", Comeback.DAY, 3, Optional.empty()),
                        new Power(PowerKind.FEATURE, "Aliento de fuego", Comeback.RECHARGE, 1, Optional.of(5)));
        assertThat(dragon.powers(true)).extracting(Power::times).containsExactly(4, 1);
    }

    @Test
    void theSpellsOfTheDayAreCountedOneByOne() {
        var mage = Monsters.with(Map.of(Section.ACTIONS, List.of(feature("Lanzamiento de conjuros", """
                        El mago lanza uno de los siguientes conjuros:

                        - **A voluntad:** *detectar magia*, *luz*
                        - **2/día cada uno:** *bola de fuego* (versión de nivel 4), *invisibilidad*
                        - **1/día:** *volar*"""))));

        assertThat(mage.powers(false))
                .containsExactly(
                        new Power(PowerKind.SPELL, "bola de fuego", Comeback.DAY, 2, Optional.empty()),
                        new Power(PowerKind.SPELL, "invisibilidad", Comeback.DAY, 2, Optional.empty()),
                        new Power(PowerKind.SPELL, "volar", Comeback.DAY, 1, Optional.empty()));
    }

    @Test
    void nobodyHasSoManySpellsADay() {
        var monster = Monsters.with(
                Map.of(Section.TRAITS, List.of(feature("Lanzamiento de conjuros", "- **99999999999/día:** *escudo*"))));

        assertThat(monster.powers(false)).isEmpty();
    }

    @Test
    void theReactionAndTheLegendaryActionsComeBackWithItsTurn() {
        var knight = Monsters.with(Map.of(Section.REACTIONS, List.of(feature("Parada", "…"))));
        var dragon = Monsters.legendary(new LegendaryUses(3, 4));

        assertThat(knight.powers(false))
                .containsExactly(new Power(PowerKind.REACTION, "", Comeback.TURN, 1, Optional.empty()));
        assertThat(dragon.powers(false))
                .containsExactly(new Power(PowerKind.LEGENDARY_ACTIONS, "", Comeback.TURN, 3, Optional.empty()));
        assertThat(dragon.powers(true)).extracting(Power::times).containsExactly(4);
    }

    @Test
    void whatIsNotWrittenIsNotKept() {
        var monster = Monsters.with(Map.of(Section.ACTIONS, List.of(), Section.TRAITS, List.of(feature("Sutil", ""))));

        assertThat(monster.features()).containsOnlyKeys(Section.TRAITS);
        assertThat(monster.features(Section.ACTIONS)).isEmpty();
    }

    @Test
    void whatRechargesNeedsANumberOfADie() {
        assertThatThrownBy(() -> new Uses(UsesPer.RECHARGE, 1, Optional.empty(), Optional.empty()))
                .isInstanceOf(RefusedException.class);
        assertThatThrownBy(() -> new Uses(UsesPer.RECHARGE, 1, Optional.empty(), Optional.of(7)))
                .isInstanceOf(RefusedException.class);
        assertThatThrownBy(() -> new Uses(UsesPer.DAY, 1, Optional.empty(), Optional.of(5)))
                .isInstanceOf(RefusedException.class);
        assertThatThrownBy(() -> new Uses(UsesPer.DAY, 3, Optional.of(2), Optional.empty()))
                .isInstanceOf(RefusedException.class);
    }
}
