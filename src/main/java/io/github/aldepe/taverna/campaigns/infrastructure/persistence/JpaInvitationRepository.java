package io.github.aldepe.taverna.campaigns.infrastructure.persistence;

import io.github.aldepe.taverna.campaigns.application.InvitationRepositoryPort;
import io.github.aldepe.taverna.campaigns.domain.CampaignId;
import io.github.aldepe.taverna.campaigns.domain.Invitation;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
class JpaInvitationRepository implements InvitationRepositoryPort {

    private final InvitationJpaRepository invitations;

    JpaInvitationRepository(InvitationJpaRepository invitations) {
        this.invitations = invitations;
    }

    @Override
    public Optional<Invitation> of(CampaignId campaign) {
        return invitations.findById(campaign.value()).map(InvitationEntity::toInvitation);
    }

    @Override
    public Optional<Invitation> find(String secret) {
        return invitations.findBySecret(secret).map(InvitationEntity::toInvitation);
    }

    @Override
    public Optional<Invitation> findAndHold(String secret) {
        return invitations.findAndLockBySecret(secret).map(InvitationEntity::toInvitation);
    }

    @Override
    public void put(Invitation invitation) {
        invitations.save(new InvitationEntity(invitation));
    }

    @Override
    public void delete(CampaignId campaign) {
        invitations.deleteDirectly(campaign.value());
    }
}
