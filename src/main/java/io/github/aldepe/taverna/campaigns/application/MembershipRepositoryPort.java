package io.github.aldepe.taverna.campaigns.application;

import io.github.aldepe.taverna.campaigns.domain.CampaignId;
import io.github.aldepe.taverna.campaigns.domain.Membership;
import io.github.aldepe.taverna.shared.AccountId;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MembershipRepositoryPort {

    Optional<Membership> find(CampaignId campaign, AccountId account);

    List<Membership> of(AccountId account);

    List<Membership> in(Collection<CampaignId> campaigns);

    void add(Membership membership);

    void remove(Membership membership);
}
