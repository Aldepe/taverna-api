package io.github.aldepe.taverna.catalogue.infrastructure.source;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class EnglishTextTest {

    @Test
    void theMarksAreTheOnesThatTavernaKnows() {
        assertThat(EnglishText.clean("**_Fire._** See [the rules](https://example.com/rules).<br>It _burns_."))
                .isEqualTo("**Fire.** See the rules.\n\nIt *burns*.");
        assertThat(EnglishText.withSpells("3/day each: fly, invisibility (self only, once)"))
                .isEqualTo("- **3/day each:** *fly*, *invisibility* (self only, once)");
    }

    /** It comes from outside. One of these took more than half a minute, and it could be a hundred times longer. */
    @ParameterizedTest
    @ValueSource(strings = {"[", "[a](", "**_ ", "_", "***", "at will (", "at will: a, ", "at will: a "})
    @Timeout(20)
    void aTextThatIsMadeOnPurposeDoesNotTakeLong(String again) {
        assertThat(EnglishText.withSpells(EnglishText.clean(again.repeat(100_000))))
                .isNotNull();
    }
}
