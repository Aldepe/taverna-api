package io.github.aldepe.taverna.campaigns.infrastructure.persistence;

import io.github.aldepe.taverna.campaigns.application.CampaignRepositoryPort;
import io.github.aldepe.taverna.campaigns.domain.Campaign;
import io.github.aldepe.taverna.campaigns.domain.CampaignId;
import io.github.aldepe.taverna.campaigns.domain.CampaignProblem;
import io.github.aldepe.taverna.shared.RefusedException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.OptimisticLockException;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
class JpaCampaignRepository implements CampaignRepositoryPort {

    private final CampaignJpaRepository campaigns;
    private final EntityManager entities;

    JpaCampaignRepository(CampaignJpaRepository campaigns, EntityManager entities) {
        this.campaigns = campaigns;
        this.entities = entities;
    }

    @Override
    public Optional<Campaign> find(CampaignId id) {
        return campaigns.findById(id.value()).map(CampaignEntity::toCampaign);
    }

    @Override
    public List<Campaign> find(Collection<CampaignId> ids) {
        return campaigns.findAllById(ids.stream().map(CampaignId::value).toList()).stream()
                .map(CampaignEntity::toCampaign)
                .toList();
    }

    @Override
    public void add(Campaign campaign) {
        entities.persist(new CampaignEntity(campaign));
    }

    @Override
    public Campaign save(Campaign campaign) {
        var saved = campaigns.findById(campaign.id().value()).orElseThrow();
        if (!saved.isVersion(campaign.version())) {
            throw new RefusedException(CampaignProblem.CHANGED_MEANWHILE);
        }
        saved.edit(campaign);
        try {
            // Now, and not at the end of the transaction, to be able to say what was wrong.
            entities.flush();
        } catch (OptimisticLockException changed) {
            throw new RefusedException(CampaignProblem.CHANGED_MEANWHILE, changed);
        }
        return saved.toCampaign();
    }

    @Override
    public void delete(CampaignId id) {
        campaigns.deleteDirectly(id.value());
    }
}
