package io.github.aldepe.taverna.catalogue.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.catalogue.domain.CatalogueProblem;
import io.github.aldepe.taverna.catalogue.domain.Entry;
import io.github.aldepe.taverna.catalogue.domain.Question;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.shared.Viewer;
import java.util.List;

/** Everybody looks at the catalogue from inside a campaign, because there they are the DM or a player. */
@UseCase
public class ReadCatalogue {

    private final CampaignSeats seats;
    private final EntryRepositoryPort entries;

    ReadCatalogue(CampaignSeats seats, EntryRepositoryPort entries) {
        this.seats = seats;
        this.entries = entries;
    }

    public List<Entry> look(CampaignId campaign, AccountId who, Question question) {
        return entries.look(viewer(campaign, who), question);
    }

    /** To whoever cannot see it, it says the same as if there was none. */
    public Entry read(CampaignId campaign, AccountId who, EntryId id) {
        var viewer = viewer(campaign, who);
        return entries.find(id)
                .filter(entry -> entry.visibleTo(viewer))
                .orElseThrow(() -> new RefusedException(CatalogueProblem.ENTRY_NOT_FOUND));
    }

    private Viewer viewer(CampaignId campaign, AccountId who) {
        return new Viewer(who, seats.asMember(campaign, who).dm());
    }
}
