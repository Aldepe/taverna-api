package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.story.domain.Tie;
import io.github.aldepe.taverna.story.domain.TieId;
import java.util.List;
import java.util.Optional;

public interface TieRepositoryPort {

    Optional<Tie> find(CampaignId campaign, TieId id);

    /** In the order in which they were written. */
    List<Tie> in(CampaignId campaign);

    int count(CampaignId campaign, AccountId author);

    void add(Tie tie);

    void save(Tie tie);

    void delete(TieId id);

    /** Nothing is shown any more to somebody who has left. */
    void forget(CampaignId campaign, AccountId reader);
}
