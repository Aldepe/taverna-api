package io.github.aldepe.taverna.campaigns.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class InvitationTest {

    private static final Instant NOW = Instant.parse("2026-12-29T18:00:00Z");

    @Test
    void worksUntilTheLastDay() {
        var invitation = invitation(7, 5);

        assertThat(invitation.worksAt(NOW.plus(Duration.ofDays(7)).minusMillis(1)))
                .isTrue();
        assertThat(invitation.worksAt(NOW.plus(Duration.ofDays(7)))).isFalse();
    }

    @Test
    void worksUntilTheLastUse() {
        var invitation = invitation(7, 2);

        assertThat(invitation.usedOnceMore().worksAt(NOW)).isTrue();
        assertThat(invitation.usedOnceMore().usedOnceMore().worksAt(NOW)).isFalse();
        assertThatIllegalArgumentException()
                .isThrownBy(() -> invitation.usedOnceMore().usedOnceMore().usedOnceMore());
    }

    @ParameterizedTest
    @CsvSource({"0, 5", "31, 5", "7, 0", "7, 21"})
    void hasReasonableLimits(int days, int people) {
        assertThatExceptionOfType(RefusedException.class)
                .isThrownBy(() -> invitation(days, people))
                .returns(CampaignProblem.INVITATION_LIMITS, RefusedException::reason);
    }

    @Test
    void doesNotPrintItsSecret() {
        var invitation = invitation(7, 5);

        assertThat(invitation.toString()).doesNotContain(invitation.secret());
    }

    private static Invitation invitation(int days, int people) {
        return Invitation.createdAt(NOW, CampaignId.random(), days, people);
    }
}
