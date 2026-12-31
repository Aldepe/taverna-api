package io.github.aldepe.taverna.copies.domain;

import io.github.aldepe.taverna.shared.CampaignId;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Everything as it was at some moment.
 *
 * @param id the date, which is also the name of its folder
 * @param tried whether it has been restored somewhere else to see that it works
 * @param mark what the database said that it had. With the same one, nothing has changed
 * @param here whether it is in this PC
 * @param away whether it is also in the other place
 */
public record Copy(
        String id,
        Instant madeAt,
        CopyReason reason,
        boolean tried,
        String mark,
        long bytes,
        List<CopiedCampaign> campaigns,
        boolean here,
        boolean away) {

    /** A campaign that is in a copy, with the name that it had then. */
    public record CopiedCampaign(CampaignId id, String name, String dm) {}

    public Copy {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(madeAt, "madeAt");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(mark, "mark");
        campaigns = List.copyOf(campaigns);
        if (!here && !away) {
            throw new IllegalArgumentException("A copy has to be somewhere");
        }
    }
}
