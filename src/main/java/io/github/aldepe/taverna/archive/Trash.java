package io.github.aldepe.taverna.archive;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Deletable;
import java.util.Optional;
import java.util.UUID;

/** For the modules where something can be deleted. What goes away stays here for some time, as it was. */
public interface Trash {

    /**
     * @param campaign empty when it is of whoever deletes it, in all of their campaigns
     * @param name how somebody would look for it
     */
    record Discard(Optional<CampaignId> campaign, AccountId who, Deletable kind, UUID id, String name) {

        public static Discard of(CampaignId campaign, AccountId who, Deletable kind, UUID id, String name) {
            return new Discard(Optional.of(campaign), who, kind, id, name);
        }
    }

    /** Does what deletes it, in the same transaction, and keeps everything that has gone with it. */
    void keeping(Discard what, Runnable deletion);
}
