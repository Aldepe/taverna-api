package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.tabletop.domain.Creature;
import io.github.aldepe.taverna.tabletop.domain.CreatureId;
import java.util.List;
import java.util.Optional;

public interface CreatureRepositoryPort {

    Optional<Creature> find(CreatureId id);

    /** The ones that somebody plays with, by name. */
    List<Creature> charactersIn(CampaignId campaign);

    List<Creature> of(CampaignId campaign, AccountId owner);

    int count(CampaignId campaign);

    void add(Creature creature);

    void save(Creature creature);

    void delete(CreatureId id);

    /** The ones that nobody plays with and that have lost their last token. */
    void deleteAbandoned(CampaignId campaign);
}
