package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.dice.QuietDice;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.Combat;
import java.util.List;
import java.util.Optional;

/** What the DM decides about a combat: who is in it, who goes first when two tie, and when it is over. */
@UseCase
public class RunCombat {

    private final Desk desk;
    private final Pieces pieces;
    private final CombatRepositoryPort combats;
    private final QuietDice dice;

    RunCombat(Desk desk, Pieces pieces, CombatRepositoryPort combats, QuietDice dice) {
        this.desk = desk;
        this.pieces = pieces;
        this.combats = combats;
        this.dice = dice;
    }

    /** Starts a combat with these. If there is already one, they join it. */
    public void join(CampaignId campaign, MapId id, AccountId who, List<TokenId> which) {
        var turn = desk.turnOfDm(campaign, who);
        var map = turn.open(id);
        var tokens = which.stream().map(token -> turn.tokenOn(map, token)).toList();
        var before = combats.on(id);
        pieces.save(
                turn,
                map,
                before,
                Optional.of(before.orElseGet(() -> Combat.on(id)).joinedBy(tokens, () -> dice.roll(20))));
    }

    public void leave(CampaignId campaign, MapId id, AccountId who, TokenId which) {
        var turn = desk.turnOfDm(campaign, who);
        var map = turn.open(id);
        pieces.leaveTheCombat(turn, map, turn.tokenOn(map, which));
    }

    public void playBefore(CampaignId campaign, MapId id, AccountId who, TokenId which, TokenId other) {
        var turn = desk.turnOfDm(campaign, who);
        var map = turn.open(id);
        var combat = pieces.combatOn(turn, map);
        pieces.save(turn, map, Optional.of(combat), Optional.of(combat.playingBefore(which, other)));
    }

    /** The states that were counting rounds end with it. */
    public void end(CampaignId campaign, MapId id, AccountId who) {
        var turn = desk.turnOfDm(campaign, who);
        var map = turn.open(id);
        combats.on(id).ifPresent(combat -> {
            pieces.save(turn, map, Optional.of(combat), Optional.empty());
            for (var fighter : combat.fighters()) {
                var creature = fighter.token().creature();
                pieces.save(turn, creature, creature.afterTheCombat());
            }
        });
    }
}
