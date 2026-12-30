package io.github.aldepe.taverna.catalogue.application;

import io.github.aldepe.taverna.catalogue.EntryLoan;
import io.github.aldepe.taverna.catalogue.domain.Entry;
import io.github.aldepe.taverna.catalogue.domain.Question;
import io.github.aldepe.taverna.catalogue.domain.Reader;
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
    private final List<EntryLoan> loans;

    ReadCatalogue(Shelves shelves, EntryRepositoryPort entries, List<EntryLoan> loans) {
        this.shelves = shelves;
        this.entries = entries;
        this.loans = List.copyOf(loans);
    }

    public List<Entry> look(CampaignId campaign, AccountId who, Question question) {
        return entries.look(shelves.member(campaign, who), question);
    }

    /**
     * To whoever cannot see it, it says the same as if there was none. Another module can have lent it to a player, and it
     * is still only from the ones that their DM could read.
     */
    public Entry read(CampaignId campaign, AccountId who, EntryId id) {
        var reader = shelves.member(campaign, who);
        var isLent = !reader.isTheDm() && loans.stream().anyMatch(module -> module.isLent(campaign, who, id));
        return shelves.find(id, isLent ? new Reader(reader.dm(), true) : reader);
    }
}
