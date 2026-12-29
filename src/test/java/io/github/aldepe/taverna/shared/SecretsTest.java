package io.github.aldepe.taverna.shared;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class SecretsTest {

    @Test
    void areLongAndNeverRepeat() {
        var secrets = Stream.generate(Secrets::random).limit(1000).toList();

        assertThat(secrets).doesNotHaveDuplicates().allMatch(secret -> secret.matches("[A-Za-z0-9_-]{43}"));
    }

    @Test
    void theHashIsAlwaysTheSame() {
        assertThat(Secrets.hash("taverna"))
                .isEqualTo(Secrets.hash("taverna"))
                .isNotEqualTo(Secrets.hash("Taverna"))
                .matches("[0-9a-f]{64}");
    }
}
