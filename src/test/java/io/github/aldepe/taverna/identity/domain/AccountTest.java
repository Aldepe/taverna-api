package io.github.aldepe.taverna.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.RefusedException;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class AccountTest {

    private static final Account NEREA =
            new Account(AccountId.random(), new EmailAddress("nerea@ejemplo.es"), " Nerea ", Instant.EPOCH, false);

    @Test
    void theNameIsCleaned() {
        assertThat(NEREA.name()).isEqualTo("Nerea");
        assertThat(NEREA.withName("Nerea\nla  Bruja").name()).isEqualTo("Nerea la Bruja");
    }

    @Test
    void theNameHasALimit() {
        assertThatExceptionOfType(RefusedException.class)
                .isThrownBy(() -> NEREA.withName("N".repeat(41)))
                .returns(AccountProblem.NAME_NOT_VALID, RefusedException::reason);
    }
}
