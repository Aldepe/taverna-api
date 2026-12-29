package io.github.aldepe.taverna.campaigns.application;

import io.github.aldepe.taverna.campaigns.domain.CampaignId;
import io.github.aldepe.taverna.campaigns.domain.CampaignProblem;
import io.github.aldepe.taverna.campaigns.domain.Membership;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.function.Predicate;

@UseCase
public class RemovePlayer {

    private final MembershipRepositoryPort members;
    private final CampaignAccess access;

    public RemovePlayer(MembershipRepositoryPort members) {
        this.members = members;
        this.access = new CampaignAccess(members);
    }

    public void execute(CampaignId id, AccountId who, AccountId player) {
        access.asDm(id, who);
        members.remove(members.find(id, player)
                .filter(Predicate.not(Membership::isDm))
                .orElseThrow(() -> new RefusedException(CampaignProblem.PLAYER_NOT_FOUND)));
    }
}
