package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.campaigns.CampaignChanges;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;

/** The characters of somebody who leaves the campaign stay on the maps, and only the DM moves them. */
@UseCase
public class LeaveTokensBehind implements CampaignChanges {

    private final Desk desk;
    private final Pieces pieces;
    private final CreatureRepositoryPort creatures;
    private final FogRepositoryPort fogs;

    LeaveTokensBehind(Desk desk, Pieces pieces, CreatureRepositoryPort creatures, FogRepositoryPort fogs) {
        this.desk = desk;
        this.pieces = pieces;
        this.creatures = creatures;
        this.fogs = fogs;
    }

    @Override
    public void left(CampaignId campaign, AccountId account) {
        var turn = desk.turnAfterLeaving(campaign, account);
        for (var creature : creatures.of(campaign, account)) {
            pieces.save(turn, creature, creature.looking(creature.look().withoutOwner()));
        }
        creatures.deleteAbandoned(campaign);
        fogs.forget(campaign, account);
    }
}
