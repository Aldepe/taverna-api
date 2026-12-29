package io.github.aldepe.taverna.campaigns.application;

import io.github.aldepe.taverna.campaigns.domain.Campaign;
import io.github.aldepe.taverna.campaigns.domain.CampaignId;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CampaignRepositoryPort {

    Optional<Campaign> find(CampaignId id);

    List<Campaign> find(Collection<CampaignId> ids);

    void add(Campaign campaign);

    /** Refuses when the version is not the one that is saved. */
    Campaign save(Campaign campaign);

    /** With everything in it. */
    void delete(CampaignId id);
}
