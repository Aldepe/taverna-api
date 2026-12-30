package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.dice.DiceTray;
import io.github.aldepe.taverna.dice.DiceTray.Piece;
import io.github.aldepe.taverna.dice.DiceTray.Purpose;
import io.github.aldepe.taverna.dice.DiceTray.Throw;
import io.github.aldepe.taverna.rulebook.Edge;
import io.github.aldepe.taverna.rulebook.Formula;
import io.github.aldepe.taverna.rulebook.RollKind;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.RollId;
import io.github.aldepe.taverna.shared.Secrecy;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import io.github.aldepe.taverna.tabletop.domain.Token;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Each player writes the one of their character, or asks for it to be rolled. The DM can write any of them. */
@UseCase
public class WriteInitiative {

    private final Desk desk;
    private final Pieces pieces;
    private final DiceTray tray;

    WriteInitiative(Desk desk, Pieces pieces, DiceTray tray) {
        this.desk = desk;
        this.pieces = pieces;
        this.tray = tray;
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

    /** Only once. Whoever already has one keeps it. Everybody sees the die, unless it is the one of somebody hidden. */
    public void roll(CampaignId campaign, MapId id, AccountId who, TokenId which) {
        var turn = desk.turnOf(campaign, who);
        var map = turn.open(id);
        var token = turn.ownTokenOn(map, which);
        var combat = pieces.combatOn(turn, map);
        var fighter = combat.fighter(which);
        if (fighter.isEmpty() || fighter.get().initiative().isEmpty()) {
            var value = tray.roll(campaign, who, dieFor(token)).total();
            pieces.save(turn, map, Optional.of(combat), Optional.of(combat.withInitiative(which, value)));
        }
    }

    private static Throw dieFor(Token token) {
        var creature = token.creature();
        return new Throw(
                new RollId(UUID.randomUUID()),
                Optional.of(creature.id()),
                creature.look().name(),
                new Purpose(RollKind.INITIATIVE, "", ""),
                List.of(new Piece("", Formula.d20(Edge.NONE, creature.stats().initiativeBonus()))),
                Edge.NONE,
                token.hidden() ? Secrecy.ONLY_DM : Secrecy.EVERYBODY,
                List.of(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty());
    }
}
