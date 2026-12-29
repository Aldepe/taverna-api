package io.github.aldepe.taverna.campaigns.application;

import io.github.aldepe.taverna.campaigns.domain.CampaignId;
import io.github.aldepe.taverna.campaigns.domain.Invitation;
import java.util.Optional;

public interface InvitationRepositoryPort {

    Optional<Invitation> of(CampaignId campaign);

    Optional<Invitation> find(String secret);

    /** Whoever comes next with the same secret waits until this use case ends. */
    Optional<Invitation> findAndHold(String secret);

    /** Takes the place of the one the campaign had, if it had one. */
    void put(Invitation invitation);

    void delete(CampaignId campaign);
}
