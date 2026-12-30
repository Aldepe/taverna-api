package io.github.aldepe.taverna.catalogue.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.campaigns.Seat;
import io.github.aldepe.taverna.catalogue.domain.CatalogueProblem;
import io.github.aldepe.taverna.catalogue.domain.Entry;
import io.github.aldepe.taverna.catalogue.domain.Reader;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.Helper;
import io.github.aldepe.taverna.shared.RefusedException;

/** Who is looking, and what there is for them. */
@Helper
final class Shelves {

    private final CampaignSeats seats;
    private final EntryRepositoryPort entries;

    Shelves(CampaignSeats seats, EntryRepositoryPort entries) {
        this.seats = seats;
        this.entries = entries;
    }

    Reader member(CampaignId campaign, AccountId who) {
        if (seats.asMember(campaign, who).dm()) {
            return new Reader(who, true);
        }
        var dm = seats.in(campaign).stream().filter(Seat::dm).findFirst().orElseThrow();
        return new Reader(dm.account(), false);
    }

    Reader dm(CampaignId campaign, AccountId who) {
        seats.asDm(campaign, who);
        return new Reader(who, true);
    }

    Entry find(EntryId id, Reader reader) {
        return entries.find(id)
                .filter(entry -> entry.visibleTo(reader))
                .orElseThrow(() -> new RefusedException(CatalogueProblem.ENTRY_NOT_FOUND));
    }

    Entry findOwn(EntryId id, Reader dm) {
        var entry = find(id, dm);
        entry.mustBeOwn();
        return entry;
    }
}
