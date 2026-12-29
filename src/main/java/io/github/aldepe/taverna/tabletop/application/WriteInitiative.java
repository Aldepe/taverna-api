package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import io.github.aldepe.taverna.tabletop.domain.TokenId;
import java.util.Optional;

/** Each player writes the one of their character, or asks for it to be rolled. The DM can write any of them. */
@UseCase
public class WriteInitiative {

    private final Desk desk;
    private final Pieces pieces;
    private final DicePort dice;

    WriteInitiative(Desk desk, Pieces pieces, DicePort dice) {
        this.desk = desk;
        this.pieces = pieces;
        this.dice = dice;
    }

    /** A player can correct theirs until the first round. */
    public void write(CampaignId campaign, MapId id, AccountId who, TokenId which, int value) {
        var turn = desk.turnOf(campaign, who);
        var map = turn.open(id);
        turn.ownTokenOn(map, which);
        var combat = pieces.combatOn(turn, map);
        // The round is the one that they see. If it has begun with somebody hidden, they do not know it yet.
        var hasBegun = combat.seenBy(turn.viewer()).orElseThrow().round() > 0;
        if (hasBegun
                && !turn.viewer().dm()
                && combat.fighter(which)
                        .filter(fighter -> fighter.initiative().isPresent())
                        .isPresent()) {
            throw new RefusedException(TabletopProblem.INITIATIVE_WRITTEN);
        }
        pieces.save(turn, map, Optional.of(combat), Optional.of(combat.withInitiative(which, value)));
    }

    /** Only once. Whoever already has one keeps it. */
    public void roll(CampaignId campaign, MapId id, AccountId who, TokenId which) {
        var turn = desk.turnOf(campaign, who);
        var map = turn.open(id);
        var creature = turn.ownTokenOn(map, which).creature();
        var combat = pieces.combatOn(turn, map);
        var fighter = combat.fighter(which);
        if (fighter.isEmpty() || fighter.get().initiative().isEmpty()) {
            var value = dice.d20() + creature.stats().initiativeBonus();
            pieces.save(turn, map, Optional.of(combat), Optional.of(combat.withInitiative(which, value)));
        }
    }
}
