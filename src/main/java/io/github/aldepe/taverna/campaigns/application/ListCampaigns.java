package io.github.aldepe.taverna.campaigns.application;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toMap;

import io.github.aldepe.taverna.campaigns.domain.Campaign;
import io.github.aldepe.taverna.campaigns.domain.CampaignId;
import io.github.aldepe.taverna.campaigns.domain.Membership;
import io.github.aldepe.taverna.identity.AccountDirectory;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** The campaigns of somebody, whatever their role is. The last one they joined goes first. */
@UseCase
public class ListCampaigns {

    private final CampaignRepositoryPort campaigns;
    private final MembershipRepositoryPort members;
    private final AccountDirectory accounts;

    public ListCampaigns(
            CampaignRepositoryPort campaigns, MembershipRepositoryPort members, AccountDirectory accounts) {
        this.campaigns = campaigns;
        this.members = members;
        this.accounts = accounts;
    }

    public List<CampaignSummary> execute(AccountId who) {
        var mine = members.of(who);
        if (mine.isEmpty()) {
            return List.of();
        }
        var ids = mine.stream().map(Membership::campaign).toList();
        Map<CampaignId, Campaign> found = campaigns.find(ids).stream().collect(toMap(Campaign::id, c -> c));
        Map<CampaignId, List<Membership>> everybody =
                members.in(ids).stream().collect(groupingBy(Membership::campaign));
        var names = accounts.namesOf(
                everybody.values().stream().map(ListCampaigns::dmOf).toList());

        return mine.stream()
                .sorted(Comparator.comparing(Membership::joinedAt).reversed())
                .map(membership -> {
                    var group = everybody.get(membership.campaign());
                    return new CampaignSummary(
                            found.get(membership.campaign()),
                            membership.role(),
                            names.get(dmOf(group)),
                            group.size() - 1);
                })
                .toList();
    }

    private static AccountId dmOf(List<Membership> group) {
        return group.stream().filter(Membership::isDm).findFirst().orElseThrow().account();
    }
}
