package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.BlowId;
import io.github.aldepe.taverna.tabletop.domain.BlowKind;
import io.github.aldepe.taverna.tabletop.domain.Condition;
import io.github.aldepe.taverna.tabletop.domain.State;
import java.util.Optional;

/**
 * What happens to a character without needing a map: a potion on the way, or somebody who catches a poison. Each player
 * does it with theirs, and the DM with anybody.
 */
@UseCase
public class CareForCharacter {

    private final Desk desk;
    private final Pieces pieces;
    private final Blows blows;

    CareForCharacter(Desk desk, Pieces pieces, Blows blows) {
        this.desk = desk;
        this.pieces = pieces;
        this.blows = blows;
    }

    /** The web chooses the identifier, so a blow that arrives twice only hurts once. */
    public void strike(CampaignId campaign, AccountId who, CreatureId id, BlowId blow, BlowKind kind, int amount) {
        var turn = desk.turnOf(campaign, who);
        blows.strike(turn, turn.ownCharacter(id), blow, kind, amount);
    }

    public void undo(CampaignId campaign, AccountId who, CreatureId id, BlowId blow) {
        var turn = desk.turnOf(campaign, who);
        turn.ownCharacter(id);
        blows.undo(turn, blow);
    }

    public void put(CampaignId campaign, AccountId who, CreatureId id, Condition condition, int level) {
        var turn = desk.turnOf(campaign, who);
        var character = turn.ownCharacter(id);
        pieces.save(turn, character, character.under(new State(condition, level, Optional.empty())));
    }

    public void takeAway(CampaignId campaign, AccountId who, CreatureId id, Condition condition) {
        var turn = desk.turnOf(campaign, who);
        var character = turn.ownCharacter(id);
        pieces.save(turn, character, character.freeOf(condition));
    }
}
