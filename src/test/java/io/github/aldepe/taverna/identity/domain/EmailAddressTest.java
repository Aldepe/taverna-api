package io.github.aldepe.taverna.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import io.github.aldepe.taverna.shared.RefusedException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class EmailAddressTest {

    @Test
    void capitalLettersAndSpacesAroundItDoNotMatter() {
        assertThat(new EmailAddress(" Nerea.Gil+rol@Ejemplo.ES "))
                .isEqualTo(new EmailAddress("nerea.gil+rol@ejemplo.es"));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "",
                "nerea",
                "nerea@",
                "@ejemplo.es",
                "nerea@ejemplo..es",
                "nerea gil@ejemplo.es",
                "nerea@ejemplo.es\r\nBcc: todos@ejemplo.es",
                "nerea@ejemplo.es, jon@ejemplo.es",
                "Nerea <nerea@ejemplo.es>"
            })
    void whatIsNotOneAddressIsRefused(String text) {
        assertThatExceptionOfType(RefusedException.class).isThrownBy(() -> new EmailAddress(text));
    }

    @Test
    void anEndlessAddressIsRefusedQuickly() {
        var endless = "a".repeat(200) + "@" + "a-".repeat(100_000);

        assertThatExceptionOfType(RefusedException.class).isThrownBy(() -> new EmailAddress(endless));
    }
}
