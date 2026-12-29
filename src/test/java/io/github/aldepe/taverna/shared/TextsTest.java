package io.github.aldepe.taverna.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TextsTest {

    private enum Problem implements Reason {
        WRONG;

        @Override
        public Kind kind() {
            return Kind.NOT_ACCEPTABLE;
        }

        @Override
        public String explanation() {
            return "Wrong";
        }
    }

    @Test
    void aNameIsLeftInOneLine() {
        assertThat(Texts.name("  La sombra\n\t del\u00a0faro ", 20, Problem.WRONG))
                .isEqualTo("La sombra del faro");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "\u200b", "\u00a0\u2003", "123456"})
    void aNameNeedsSomethingToReadAndCannotBeTooLong(String name) {
        assertThatExceptionOfType(RefusedException.class).isThrownBy(() -> Texts.name(name, 5, Problem.WRONG));
    }

    @Test
    void paragraphsKeepTheirLines() {
        assertThat(Texts.paragraphs(" Uno\r\n\r\nDos\u0000 ", 10, Problem.WRONG))
                .isEqualTo("Uno\n\nDos");
        assertThat(Texts.paragraphs("  ", 10, Problem.WRONG)).isEmpty();
    }

    @Test
    void paragraphsHaveALimitToo() {
        assertThatExceptionOfType(RefusedException.class)
                .isThrownBy(() -> Texts.paragraphs("123456", 5, Problem.WRONG));
    }
}
