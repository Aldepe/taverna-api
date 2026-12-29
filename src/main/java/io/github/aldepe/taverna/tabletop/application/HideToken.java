package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.TokenId;

/** Hiding a token takes it away from the screens of the players, and from their combat. */
@UseCase
public class HideToken {

    private final Desk desk;
    private final Pieces pieces;

    HideToken(Desk desk, Pieces pieces) {
        this.desk = desk;
        this.pieces = pieces;
    }

    /** The version is the one that was on the screen, so that nobody undoes what they have not seen. */
    public void execute(CampaignId campaign, MapId id, AccountId who, TokenId which, boolean hidden, int version) {
        var turn = desk.turnOfDm(campaign, who);
        var token = turn.tokenOn(turn.open(id), which);
        Desk.mustBeVersion(token.version(), version);
        pieces.save(turn, token, token.hidden(hidden));
    }
}
