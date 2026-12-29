package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.Condition;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.State;
import io.github.aldepe.taverna.tabletop.domain.TokenId;
import java.util.Optional;

/** Each player puts the states on their character, and the DM on anybody. */
@UseCase
public class ChangeStates {

    private final Desk desk;
    private final Pieces pieces;

    ChangeStates(Desk desk, Pieces pieces) {
        this.desk = desk;
        this.pieces = pieces;
    }

    /** With some rounds, it ends by itself. That is only possible for somebody who is fighting. */
    public void put(
            CampaignId campaign,
            MapId id,
            AccountId who,
            TokenId which,
            Condition condition,
            int level,
            Optional<Integer> rounds) {
        var turn = desk.turnOf(campaign, who);
        var map = turn.open(id);
        var creature = turn.ownTokenOn(map, which).creature();
        var lastRound = rounds.map(some -> pieces.combatOn(turn, map).lastRoundOfAState(which, some));
        pieces.save(turn, creature, creature.under(new State(condition, level, lastRound)));
    }

    public void takeAway(CampaignId campaign, MapId id, AccountId who, TokenId which, Condition condition) {
        var turn = desk.turnOf(campaign, who);
        var creature = turn.ownTokenOn(turn.open(id), which).creature();
        pieces.save(turn, creature, creature.freeOf(condition));
    }
}
