package io.github.aldepe.taverna.archive.domain;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.aldepe.taverna.archive.domain.SavedCampaign.Contents;
import io.github.aldepe.taverna.shared.CampaignId;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class SavedCampaignTest {

    static Stream<Arguments> names() {
        return Stream.of(
                Arguments.of("La sombra del faro", "La sombra del faro 2026-12-31.taverna"),
                Arguments.of("¿Quién va?", "¿Quién va 2026-12-31.taverna"),
                Arguments.of("..\\..\\windows/system32", "windows system32 2026-12-31.taverna"),
                Arguments.of("a\"; filename=\"evil.exe", "a ; filename= evil exe 2026-12-31.taverna"),
                Arguments.of("Dos\r\nlíneas", "Dos líneas 2026-12-31.taverna"),
                Arguments.of("\u202Eexe.gpj", "exe gpj 2026-12-31.taverna"),
                Arguments.of("...", "2026-12-31.taverna"),
                Arguments.of("x".repeat(500), "x".repeat(80) + " 2026-12-31.taverna"));
    }

    @ParameterizedTest
    @MethodSource("names")
    void theFileHasANameThatAnySystemTakes(String campaign, String file) {
        var saved = new SavedCampaign(
                CampaignId.random(),
                campaign,
                "1.0.0",
                20,
                Instant.parse("2026-12-31T12:00:00Z"),
                List.of(),
                new Contents(0, 0, 0, 0, 0, 0),
                true);

        assertThat(saved.fileName()).isEqualTo(file);
    }
}
