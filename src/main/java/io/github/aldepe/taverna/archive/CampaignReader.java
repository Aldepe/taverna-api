package io.github.aldepe.taverna.archive;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Reason;
import io.github.aldepe.taverna.shared.RefusedException;

/**
 * For the modules that keep something of a campaign. When one has come in a file, each of them reads what is theirs, as if
 * the DM had asked for it. If something in it makes no sense, it fails here, and nothing of that file stays.
 */
public interface CampaignReader {
    void readAll(CampaignId campaign, AccountId dm);

    /** There is no room in a file for more than what can be done by hand. With much more, everybody would notice it. */
    static void mustFit(long howMany, long most, Reason otherwise) {
        if (howMany > most) {
            throw new RefusedException(otherwise);
        }
    }
}
