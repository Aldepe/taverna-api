package io.github.aldepe.taverna.status.domain;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNoException;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class ServerHistoryTest {

    private static final Instant MONDAY = Instant.parse("2026-12-28T18:00:00Z");
    private static final Instant TUESDAY = Instant.parse("2026-12-29T18:00:00Z");

    @Test
    void theFirstStartIsAlsoTheLastOne() {
        assertThatNoException().isThrownBy(() -> new ServerHistory(1, MONDAY, MONDAY));
    }

    @Test
    void needsAtLeastOneStart() {
        assertThatIllegalArgumentException().isThrownBy(() -> new ServerHistory(0, MONDAY, MONDAY));
    }

    @Test
    void cannotEndBeforeItBegins() {
        assertThatIllegalArgumentException().isThrownBy(() -> new ServerHistory(2, TUESDAY, MONDAY));
    }
}
