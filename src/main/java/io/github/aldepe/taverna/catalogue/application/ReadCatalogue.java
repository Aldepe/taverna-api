package io.github.aldepe.taverna.catalogue.application;

import io.github.aldepe.taverna.catalogue.domain.Entry;
import io.github.aldepe.taverna.catalogue.domain.Question;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.List;

/** Everybody looks at the catalogue from inside a campaign, because there they are the DM or a player. */
@UseCase
public class ReadCatalogue {

    private final Shelves shelves;
    private final EntryRepositoryPort entries;

    ReadCatalogue(Shelves shelves, EntryRepositoryPort entries) {
        this.shelves = shelves;
        this.entries = entries;
    }

    public List<Entry> look(CampaignId campaign, AccountId who, Question question) {
        return entries.look(shelves.member(campaign, who), question);
    }

    /** To whoever cannot see it, it says the same as if there was none. */
    public Entry read(CampaignId campaign, AccountId who, EntryId id) {
        return shelves.find(id, shelves.member(campaign, who));
    }
}
