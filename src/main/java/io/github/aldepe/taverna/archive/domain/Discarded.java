package io.github.aldepe.taverna.archive.domain;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Deletable;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Something that somebody has deleted and can still come back.
 *
 * @param campaign where it was. A whole campaign was not in any, nor what somebody has in all of theirs
 * @param owner who can bring it back when it was in no campaign
 * @param by who deleted it, if they still have an account
 */
public record Discarded(
        UUID id,
        Deletable kind,
        String name,
        Optional<CampaignId> campaign,
        Optional<AccountId> owner,
        Optional<AccountId> by,
        Instant at) {

    public static final Duration KEPT = Duration.ofDays(30);
    static final int LONGEST_NAME = 200;

    public Discarded {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(campaign, "campaign");
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(by, "by");
        Objects.requireNonNull(at, "at");
        name = name.length() <= LONGEST_NAME ? name : name.substring(0, LONGEST_NAME - 1) + "…";
        if (campaign.isPresent() == owner.isPresent()) {
            throw new IllegalArgumentException("It was in a campaign, or it was of somebody");
        }
    }

    /** The DM can bring back everything of their campaign, and each player what they have deleted. */
    public boolean obeys(AccountId who, boolean dm) {
        return owner.filter(who::equals).isPresent()
                || campaign.isPresent() && (dm || by.filter(who::equals).isPresent());
    }
}
