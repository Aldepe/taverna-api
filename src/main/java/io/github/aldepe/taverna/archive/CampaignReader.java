package io.github.aldepe.taverna.archive;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;

/**
 * For the modules that keep something of a campaign. When one has come in a file, each of them reads what is theirs, as if
 * the DM had asked for it. If something in it makes no sense, it fails here, and nothing of that file stays.
 */
public interface CampaignReader {
    void readAll(CampaignId campaign, AccountId dm);
}
