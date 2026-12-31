package io.github.aldepe.taverna.catalogue.domain;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.aldepe.taverna.catalogue.application.Library;
import io.github.aldepe.taverna.catalogue.domain.Monster.Section;
import io.github.aldepe.taverna.rulebook.Beast;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class WrittenAttackTest {

    private static Optional<Beast.Attack> in(String text) {
        return WrittenAttack.in(new Feature("Mordisco", Optional.empty(), text));
    }

    @Test
    void hasItsNumbersInSpanish() {
        assertThat(in(
                        "*Tirada de ataque cuerpo a cuerpo:* +4, alcance 1,5 m. *Acierto:* 5 (1d6 + 2) de daño perforante."
                                + " Si el objetivo es una criatura Mediana, cae derribada."))
                .contains(new Beast.Attack("Mordisco", false, "", 4, "1d6", 2, "perforante"));
        assertThat(in("*Tirada de ataque a distancia:* +5, alcance 24/96 m. *Acierto:* 5 (1d8 − 1) de daño cortante."))
                .contains(new Beast.Attack("Mordisco", true, "24/96", 5, "1d8", -1, "cortante"));
        assertThat(in("*Tirada de ataque cuerpo a cuerpo:* +0, alcance 1,5 m. *Acierto:* 1 de daño perforante."))
                .contains(new Beast.Attack("Mordisco", false, "", 0, "1", 0, "perforante"));
    }

    @Test
    void hasItsNumbersInEnglishAsTheNewBooksAndTheOldOnesSayThem() {
        assertThat(in("*Melee Attack Roll:* +4, reach 5 ft. *Hit:* 5 (1d6 + 2) Piercing damage."))
                .contains(new Beast.Attack("Mordisco", false, "", 4, "1d6", 2, "perforante"));
        assertThat(in("Melee or Ranged Weapon Attack: +6 to hit, reach 5 ft. or range 20/60 ft., one target."
                        + " Hit: 11 (2d6 + 4) slashing damage."))
                .contains(new Beast.Attack("Mordisco", false, "20/60", 6, "2d6", 4, "cortante"));
    }

    @Test
    void canBeSomethingElse() {
        assertThat(in("El lobo realiza dos ataques de mordisco.")).isEmpty();
        assertThat(in("*Tirada de salvación de Destreza:* CD 12. *Fallo:* 7 (2d6) de daño de fuego."))
                .isEmpty();
    }

    @Test
    void hasNoNumbersThatNobodyCouldHave() {
        assertThat(in("Bite: +99999999999 to hit. Hit: 5 (1d6 + 2) piercing damage."))
                .isEmpty();
        assertThat(in("Bite: +4 to hit. Hit: 99999999999 (1d99999999999 + 2) piercing damage."))
                .isEmpty();
    }

    /** One of these took more than a second, and a monster can have sixty. */
    @ParameterizedTest
    @ValueSource(strings = {"1", "a", "Attack Roll ", "+1", "1 a", "9/"})
    @Timeout(10)
    void isLookedForQuicklyWhateverTheTextIs(String again) {
        var text = "+4 to hit. 1 (1d" + again.repeat(3900 / again.length());
        for (var i = 0; i < 60; i++) {
            assertThat(in(text)).isEmpty();
        }
    }

    @Test
    void isUnderstoodInAllTheAnimalsOfTheBooks() {
        var animals = Library.everything().stream()
                .map(Entry::sheet)
                .filter(Monster.class::isInstance)
                .map(Monster.class::cast)
                .filter(monster -> monster.type() == MonsterType.BEAST)
                .toList();
        assertThat(animals).hasSizeGreaterThan(80);
        for (var animal : animals) {
            for (var action : animal.features().getOrDefault(Section.ACTIONS, List.of())) {
                if (action.text().startsWith("*Tirada de ataque")) {
                    assertThat(WrittenAttack.in(action)).as(action.text()).isPresent();
                }
            }
        }
    }
}
