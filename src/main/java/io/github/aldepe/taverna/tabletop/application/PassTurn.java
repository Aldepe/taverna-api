package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.dice.QuietDice;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.Combat;
import io.github.aldepe.taverna.tabletop.domain.Creature;
import io.github.aldepe.taverna.tabletop.domain.Fighter;
import io.github.aldepe.taverna.tabletop.domain.OpenMap;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import java.util.Optional;
import java.util.function.UnaryOperator;

/**
 * Whoever asks says which turn they are looking at. If it is not that one any more, somebody else has been quicker or
 * the message has arrived twice, and there is nothing left to do. Before the first round, the turn is nobody's.
 */
@UseCase
public class PassTurn {

    private final Desk desk;
    private final Pieces pieces;
    private final QuietDice dice;

    PassTurn(Desk desk, Pieces pieces, QuietDice dice) {
        this.desk = desk;
        this.pieces = pieces;
        this.dice = dice;
    }

    /** The DM can end any turn, and each player the one of their character. */
    public void execute(CampaignId campaign, MapId id, AccountId who, Optional<TokenId> whose, int round) {
        var turn = desk.turnOf(campaign, who);
        var map = turn.open(id);
        if (!turn.viewer().dm()) {
            whose.map(token -> turn.ownTokenOn(map, token))
                    .orElseThrow(() -> new RefusedException(TabletopProblem.NOT_YOUR_TURN));
        }
        change(turn, map, whose, round, Combat::passed).ifPresent(change -> {
            var last = change.before().playing().map(PassTurn::creatureOf);
            var next = change.after().playing().map(PassTurn::creatureOf);
            var isTheSame = last.map(Creature::id).equals(next.map(Creature::id));
            last.ifPresent(creature -> {
                var tired = creature.afterItsTurn(round);
                pieces.save(turn, creature, isTheSame ? tired.beginningItsTurn(() -> dice.roll(6)) : tired);
            });
            next.filter(creature -> !isTheSame)
                    .ifPresent(creature -> pieces.save(turn, creature, creature.beginningItsTurn(() -> dice.roll(6))));
            // In the first round nobody has done anything yet, whatever they did in the last fight.
            var ready = last.isEmpty() ? change.after().fighters().stream().map(PassTurn::creatureOf) : next.stream();
            ready.forEach(pieces::begin);
        });
    }

    private static Creature creatureOf(Fighter fighter) {
        return fighter.token().creature();
    }

    /** For when somebody has gone too fast. The states that ended with the turn do not come back. */
    public void goBack(CampaignId campaign, MapId id, AccountId who, Optional<TokenId> whose, int round) {
        var turn = desk.turnOfDm(campaign, who);
        change(turn, turn.open(id), whose, round, Combat::wentBack);
    }

    private record Change(Combat before, Combat after) {}

    /** Nothing, when it was not the turn of whoever they said. */
    private Optional<Change> change(
            Desk.Turn turn, OpenMap map, Optional<TokenId> whose, int round, UnaryOperator<Combat> how) {
        var combat = pieces.combatOn(turn, map);
        if (!combat.isTheTurnOf(whose, round)) {
            return Optional.empty();
        }
        var after = how.apply(combat);
        pieces.save(turn, map, Optional.of(combat), Optional.of(after));
        return Optional.of(new Change(combat, after));
    }
}
