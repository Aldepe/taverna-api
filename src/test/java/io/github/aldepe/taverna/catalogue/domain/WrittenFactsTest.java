package io.github.aldepe.taverna.catalogue.domain;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.aldepe.taverna.catalogue.domain.Equipment.Fact;
import io.github.aldepe.taverna.rulebook.Skill;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class WrittenFactsTest {

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "1,5 kg | 1.5",
                "20 kg | 20",
                "100 g | 0.1",
                "3 lb | 1.5",
                "variable | 0",
                "1.2.3 kg | 0",
                "99999999999999 kg | 0"
            })
    void aWeightIsInKilos(String written, double kilos) {
        assertThat(WrittenFacts.kilos(written)).isEqualTo(kilos);
    }

    @Test
    void theSkillsHaveTheirBonusInBothLanguages() {
        assertThat(WrittenFacts.skills("Percepción +5, Sigilo +7"))
                .isEqualTo(Map.of(Skill.PERCEPTION, 5, Skill.STEALTH, 7));
        assertThat(WrittenFacts.skills("Perception +5, Sleight of Hand -1"))
                .isEqualTo(Map.of(Skill.PERCEPTION, 5, Skill.SLEIGHT_OF_HAND, -1));
    }

    /** What is not a number that somebody could have does not say anything, and does not break anything either. */
    @Test
    void whatNobodyCouldHaveIsNotUnderstood() {
        assertThat(WrittenFacts.skills("Percepción +99999999999, Sigilo +7")).isEqualTo(Map.of(Skill.STEALTH, 7));
        var armor = WrittenFacts.armor(
                        EquipmentCategory.MEDIUM_ARMOR,
                        Map.of(Fact.ARMOR_CLASS, "99999999999 + Des (máx. 99999999999)", Fact.STRENGTH, "99999999999"))
                .orElseThrow();
        assertThat(armor.base()).isZero();
        assertThat(armor.strength()).isZero();
        assertThat(armor.mostDexterity()).isEmpty();
    }
}
