package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.TokenId;

/** The DM can take a token away even while somebody has it in the hand. */
@UseCase
public class RemoveToken {

    private final Desk desk;
    private final Pieces pieces;

    RemoveToken(Desk desk, Pieces pieces) {
        this.desk = desk;
        this.pieces = pieces;
    }

    public void execute(CampaignId campaign, MapId id, AccountId who, TokenId which) {
        var turn = desk.turnOfDm(campaign, who);
        pieces.takeAway(turn, turn.tokenOn(turn.open(id), which));
    }
}
