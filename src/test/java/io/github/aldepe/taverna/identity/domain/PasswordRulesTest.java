package io.github.aldepe.taverna.identity.domain;

import static io.github.aldepe.taverna.identity.domain.AccountProblem.PASSWORD_TOO_EASY;
import static io.github.aldepe.taverna.identity.domain.AccountProblem.PASSWORD_TOO_LONG;
import static io.github.aldepe.taverna.identity.domain.AccountProblem.PASSWORD_TOO_SHORT;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNoException;

import io.github.aldepe.taverna.shared.RefusedException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PasswordRulesTest {

    private static final EmailAddress EMAIL = new EmailAddress("nerea.gil@ejemplo.es");

    @ParameterizedTest
    @ValueSource(
            strings = {
                "tres tristes trasgos",
                "Kr4!mpus-99xQ",
                "la taverna del dragón cojo",
                "niñez añil ñu",
                "🐉🐉🐉 fuego y ceniza",
                "correcthorsebatterystaple"
            })
    void aLongPasswordIsEnough(String password) {
        assertThatNoException().isThrownBy(() -> PasswordRules.check(password, EMAIL, "Nerea"));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "aaaaaaaaaaaaaa",
                "abababababab",
                "123456789012",
                "098765432109",
                "qwertyuiopas",
                "contraseña1234",
                "Password123456",
                "tavernataverna",
                "nerea nerea nerea",
                "nerea.gil@ejemplo.es",
                "nerea.gil2026"
            })
    void whatWouldBeTriedFirstIsNot(String password) {
        refused(password, PASSWORD_TOO_EASY);
    }

    @Test
    void hasToBeLongButNotEndless() {
        refused("once letras", PASSWORD_TOO_SHORT);
        refused("🐉🐉🐉🐉🐉🐉", PASSWORD_TOO_SHORT);
        refused("tres trasgos ".repeat(10), PASSWORD_TOO_LONG);
    }

    private static void refused(String password, AccountProblem reason) {
        assertThatExceptionOfType(RefusedException.class)
                .isThrownBy(() -> PasswordRules.check(password, EMAIL, "Nerea"))
                .returns(reason, RefusedException::reason);
    }
}
