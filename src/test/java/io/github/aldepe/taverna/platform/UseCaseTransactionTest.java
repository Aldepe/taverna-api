package io.github.aldepe.taverna.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.status.application.ServerStartRepositoryPort;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@IntegrationTest
class UseCaseTransactionTest {

    @Autowired
    SavesAndFails savesAndFails;

    @Autowired
    ServerStartRepositoryPort starts;

    @Test
    void aUseCaseThatFailsLeavesNothingSaved() {
        var before = starts.history();

        assertThatIllegalStateException().isThrownBy(savesAndFails::execute);

        assertThat(starts.history()).isEqualTo(before);
    }

    @UseCase
    static class SavesAndFails {

        private final ServerStartRepositoryPort starts;

        SavesAndFails(ServerStartRepositoryPort starts) {
            this.starts = starts;
        }

        public void execute() {
            starts.add(Instant.now());
            throw new IllegalStateException("Something went wrong after saving");
        }
    }
}
