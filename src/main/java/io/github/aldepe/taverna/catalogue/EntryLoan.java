package io.github.aldepe.taverna.catalogue;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.EntryId;

/**
 * For the modules that let a player read something that is usually only for the DM, such as the sheet of the wolf that goes
 * with their character.
 */
public interface EntryLoan {

    boolean isLent(CampaignId campaign, AccountId player, EntryId entry);
}
