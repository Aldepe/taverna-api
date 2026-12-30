package io.github.aldepe.taverna.images.domain;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import java.util.Objects;
import java.util.Optional;

/** Where an image is kept, which says who can see it. */
public sealed interface Shelf {

    default Optional<CampaignId> inCampaign() {
        return Optional.empty();
    }

    default Optional<AccountId> inAccount() {
        return Optional.empty();
    }

    record OfCampaign(CampaignId campaign) implements Shelf {

        public OfCampaign {
            Objects.requireNonNull(campaign, "campaign");
        }

        @Override
        public Optional<CampaignId> inCampaign() {
            return Optional.of(campaign);
        }
    }

    /** Only for this person, in all their campaigns. For anybody else to see it, one of them needs a copy. */
    record OfAccount(AccountId account) implements Shelf {

        public OfAccount {
            Objects.requireNonNull(account, "account");
        }

        @Override
        public Optional<AccountId> inAccount() {
            return Optional.of(account);
        }
    }
}
