package io.github.aldepe.taverna.identity.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Spring writes the body of a request in the log when somebody asks it for more detail. */
class SecretsInLogsTest {

    private static final String SECRET = "tres tristes trasgos";

    static Stream<Record> bodiesWithSecrets() {
        return Stream.of(
                new SessionController.SignInRequest("nerea@ejemplo.es", SECRET),
                new SignUpController.SignUpRequest("nerea@ejemplo.es", SECRET),
                new SignUpController.EmailLinkRequest(SECRET),
                new SignUpController.CreateAccountRequest(SECRET, SECRET, "Nerea", SECRET),
                new PasswordResetController.NewPasswordRequest(SECRET, SECRET),
                new AccountController.PasswordRequest(SECRET, SECRET),
                new AccountController.DeletionRequest(SECRET));
    }

    @ParameterizedTest
    @MethodSource("bodiesWithSecrets")
    void aRequestNeverPrintsItsSecrets(Record body) {
        assertThat(body.toString()).doesNotContain(SECRET);
    }
}
