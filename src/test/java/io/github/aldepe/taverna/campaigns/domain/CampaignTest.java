package io.github.aldepe.taverna.campaigns.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import io.github.aldepe.taverna.shared.RefusedException;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class CampaignTest {

    @Test
    void cleansWhatPeopleWrite() {
        var campaign = Campaign.createdAt(Instant.EPOCH, "  La sombra\ndel faro ", " Tres noches.\r\n\r\nY un faro. ");

        assertThat(campaign.name()).isEqualTo("La sombra del faro");
        assertThat(campaign.description()).isEqualTo("Tres noches.\n\nY un faro.");
    }

    @Test
    void needsANameButNotADescription() {
        assertThat(Campaign.createdAt(Instant.EPOCH, "A", "").description()).isEmpty();
        assertThatExceptionOfType(RefusedException.class)
                .isThrownBy(() -> Campaign.createdAt(Instant.EPOCH, " ", ""))
                .returns(CampaignProblem.NAME_NOT_VALID, RefusedException::reason);
    }

    @Test
    void hasLimits() {
        assertThatExceptionOfType(RefusedException.class)
                .isThrownBy(() -> Campaign.createdAt(Instant.EPOCH, "A".repeat(81), ""));
        assertThatExceptionOfType(RefusedException.class)
                .isThrownBy(() -> Campaign.createdAt(Instant.EPOCH, "A", "A".repeat(2001)))
                .returns(CampaignProblem.DESCRIPTION_TOO_LONG, RefusedException::reason);
    }

    @Test
    void editingKeepsWhatDoesNotChange() {
        var campaign = Campaign.createdAt(Instant.EPOCH, "A", "");
        var edited = campaign.edited("B", "C", 3);

        assertThat(edited).isEqualTo(new Campaign(campaign.id(), "B", "C", Instant.EPOCH, 3));
    }
}
