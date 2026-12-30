package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.Light;
import java.util.Optional;

/** Somebody lights a torch, or puts it out. Whoever plays with a character can do it, and the DM with anybody. */
@UseCase
public class CarryLight {

    private final Desk desk;
    private final Pieces pieces;

    CarryLight(Desk desk, Pieces pieces) {
        this.desk = desk;
        this.pieces = pieces;
    }

    public void execute(CampaignId campaign, MapId id, AccountId who, TokenId which, Optional<Light> light) {
        var turn = desk.turnOf(campaign, who);
        var creature = turn.ownTokenOn(turn.open(id), which).creature();
        pieces.save(turn, creature, creature.carrying(light));
    }
}
