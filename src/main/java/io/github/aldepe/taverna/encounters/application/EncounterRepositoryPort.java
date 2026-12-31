package io.github.aldepe.taverna.encounters.application;

import io.github.aldepe.taverna.encounters.domain.Encounter;
import io.github.aldepe.taverna.encounters.domain.Party;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.PageId;
import java.util.List;
import java.util.Optional;

public interface EncounterRepositoryPort {

    /** There is nothing until somebody changes something in it. */
    Optional<Encounter> find(PageId page);

    List<Encounter> in(CampaignId campaign);

    /** The one of the last encounter of this campaign that somebody has touched. */
    Optional<Party> lastParty(CampaignId campaign);

    void save(Encounter encounter);
}
