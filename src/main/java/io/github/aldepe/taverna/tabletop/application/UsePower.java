package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.TokenId;

/** The DM counts what a monster can only do a few times. Nobody else finds out. */
@UseCase
public class UsePower {

    private final Desk desk;
    private final Pieces pieces;

    UsePower(Desk desk, Pieces pieces) {
        this.desk = desk;
        this.pieces = pieces;
    }

    /** The place is the one that it has among its powers. The times are all the ones that it has used, not one more. */
    public void execute(CampaignId campaign, MapId id, AccountId who, TokenId which, int place, int times) {
        var turn = desk.turnOfDm(campaign, who);
        var creature = turn.tokenOn(turn.open(id), which).creature();
        pieces.save(turn, creature, creature.using(place, times));
    }
}
