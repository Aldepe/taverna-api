package io.github.aldepe.taverna.rulebook;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class FormulaTest {

    @ParameterizedTest
    @CsvSource({
        "1d20+5, 1d20+5, 1, 20",
        "d20, 1d20, 1, 20",
        "2d6 + 3, 2d6+3, 2, 12",
        "1d20-1, 1d20-1, 1, 20",
        "4d8, 4d8, 4, 32",
        "2d20kh1, 2d20kh1, 1, 20",
        "2D20KL, 2d20kl1, 1, 20",
        "4d6dl1, 4d6kh3, 3, 18",
        "4d6dh1, 4d6kl3, 3, 18",
        "1d8+2d6+4, 1d8+2d6+4, 3, 20",
        "1d8 − 1d4 + 2 + 1, 1d8-1d4+3, -3, 7",
        "7, 7, 0, 0",
        "1d100, 1d100, 1, 100"
    })
    void itReadsWhatPeopleWrite(String written, String text, int least, int most) {
        var formula = Formula.parse(written).orElseThrow();

        assertThat(formula.text()).isEqualTo(text);
        assertThat(formula.least()).isEqualTo(least);
        assertThat(formula.most()).isEqualTo(most);
        assertThat(Formula.parse(formula.text())).contains(formula);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "",
                "hola",
                "1d",
                "d",
                "1d1",
                "0d6",
                "1d20++5",
                "1d20+",
                "2d6kh3",
                "4d6dl4",
                "101d6",
                "60d6+60d6",
                "1d5000",
                "1d20;drop table roll",
                "1d6*2",
                "999999999999",
                "1d6+1d6+1d6+1d6+1d6+1d6+1d6+1d6+1d6+1d6+1d6+1d6+1d6"
            })
    void itDoesNotGuess(String written) {
        assertThat(Formula.parse(written)).isEmpty();
    }

    @Test
    void anythingVeryLongIsNotEvenRead() {
        assertThat(Formula.parse("1d6+".repeat(10_000) + "1")).isEmpty();
    }

    @Test
    void aCriticalHitHasTwiceTheDice() {
        assertThat(Formula.parse("1d8+4").orElseThrow().critical().text()).isEqualTo("2d8+4");
        assertThat(Formula.parse("2d6").orElseThrow().plus(3).text()).isEqualTo("2d6+3");
    }

    @Test
    void anAdvantageIsAnotherDie() {
        assertThat(Formula.d20(Edge.NONE, 5).text()).isEqualTo("1d20+5");
        assertThat(Formula.d20(Edge.ADVANTAGE, 5).text()).isEqualTo("2d20kh1+5");
        assertThat(Formula.d20(Edge.DISADVANTAGE, -1).text()).isEqualTo("2d20kl1-1");
        assertThat(Edge.ADVANTAGE.and(Edge.DISADVANTAGE)).isEqualTo(Edge.NONE);
        assertThat(Edge.ADVANTAGE.and(Edge.NONE)).isEqualTo(Edge.ADVANTAGE);
        assertThat(Edge.DISADVANTAGE.and(Edge.DISADVANTAGE)).isEqualTo(Edge.DISADVANTAGE);
    }
}
