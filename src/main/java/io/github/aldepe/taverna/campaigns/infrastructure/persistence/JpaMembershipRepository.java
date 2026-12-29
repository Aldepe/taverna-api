package io.github.aldepe.taverna.campaigns.infrastructure.persistence;

import io.github.aldepe.taverna.campaigns.application.MembershipRepositoryPort;
import io.github.aldepe.taverna.campaigns.domain.CampaignId;
import io.github.aldepe.taverna.campaigns.domain.Membership;
import io.github.aldepe.taverna.shared.AccountId;
import jakarta.persistence.EntityManager;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
class JpaMembershipRepository implements MembershipRepositoryPort {

    private final MembershipJpaRepository members;
    private final EntityManager entities;

    JpaMembershipRepository(MembershipJpaRepository members, EntityManager entities) {
        this.members = members;
        this.entities = entities;
    }

    @Override
    public Optional<Membership> find(CampaignId campaign, AccountId account) {
        return members.findById(new MembershipEntity.Key(campaign.value(), account.value()))
                .map(MembershipEntity::toMembership);
    }

    @Override
    public List<Membership> of(AccountId account) {
        return toMemberships(members.findByAccount(account.value()));
    }

    @Override
    public List<Membership> in(Collection<CampaignId> campaigns) {
        return toMemberships(members.findByCampaigns(
                campaigns.stream().map(CampaignId::value).toList()));
    }

    @Override
    public void add(Membership membership) {
        entities.persist(new MembershipEntity(membership));
    }

    @Override
    public void remove(Membership membership) {
        members.deleteDirectly(new MembershipEntity.Key(
                membership.campaign().value(), membership.account().value()));
    }

    private static List<Membership> toMemberships(List<MembershipEntity> rows) {
        return rows.stream().map(MembershipEntity::toMembership).toList();
    }
}
