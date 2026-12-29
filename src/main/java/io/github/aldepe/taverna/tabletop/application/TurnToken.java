package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.TokenId;

/** Makes it look somewhere else. Whoever plays with a token can also do it. */
@UseCase
public class TurnToken {

    private final Desk desk;
    private final Pieces pieces;

    TurnToken(Desk desk, Pieces pieces) {
        this.desk = desk;
        this.pieces = pieces;
    }

    public void execute(CampaignId campaign, MapId id, AccountId who, TokenId which, int degrees, int version) {
        var turn = desk.turnOf(campaign, who);
        var token = turn.ownTokenOn(turn.open(id), which);
        Desk.mustBeVersion(token.version(), version);
        pieces.save(turn, token, token.turnedTo(degrees));
    }
}
