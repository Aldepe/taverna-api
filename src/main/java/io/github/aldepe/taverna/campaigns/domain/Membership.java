package io.github.aldepe.taverna.campaigns.domain;

import io.github.aldepe.taverna.shared.AccountId;
import java.time.Instant;
import java.util.Objects;

/** Somebody who is in a campaign. */
public record Membership(CampaignId campaign, AccountId account, Role role, Instant joinedAt) {

    public Membership {
        Objects.requireNonNull(campaign, "campaign");
        Objects.requireNonNull(account, "account");
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(joinedAt, "joinedAt");
    }

    public boolean isDm() {
        return role == Role.DM;
    }
}
