package io.github.aldepe.taverna.campaigns.domain;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Secrets;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/** Lets in whoever knows its secret, for some days and for some people. */
public record Invitation(
        CampaignId campaign, String secret, Instant createdAt, Instant expiresAt, int maxUses, int uses) {

    public static final int MAX_DAYS = 30;
    public static final int MAX_USES = 20;

    public Invitation {
        Objects.requireNonNull(campaign, "campaign");
        Objects.requireNonNull(secret, "secret");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(expiresAt, "expiresAt");
        if (uses < 0 || uses > maxUses) {
            throw new IllegalArgumentException("Used " + uses + " times out of " + maxUses);
        }
    }

    public static Invitation createdAt(Instant now, CampaignId campaign, int days, int maxUses) {
        if (days < 1 || days > MAX_DAYS || maxUses < 1 || maxUses > MAX_USES) {
            throw new RefusedException(CampaignProblem.INVITATION_LIMITS);
        }
        return new Invitation(campaign, Secrets.random(), now, now.plus(Duration.ofDays(days)), maxUses, 0);
    }

    public boolean worksAt(Instant now) {
        return uses < maxUses && now.isBefore(expiresAt);
    }

    public Invitation usedOnceMore() {
        return new Invitation(campaign, secret, createdAt, expiresAt, maxUses, uses + 1);
    }

    /** The secret opens the door, so it is left out of anything that gets printed. */
    @Override
    public String toString() {
        return "Invitation[campaign=" + campaign + ", uses=" + uses + "/" + maxUses + ", expiresAt=" + expiresAt + "]";
    }
}
