package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.BlowId;
import io.github.aldepe.taverna.tabletop.domain.BlowKind;
import java.util.List;

/**
 * Takes points away from one creature or from several, or gives them back. Each player does it with their character, and
 * the DM with anybody. The web chooses the identifiers, so a blow that arrives twice only hurts once.
 */
@UseCase
public class Strike {

    private final Desk desk;
    private final Blows blows;

    Strike(Desk desk, Blows blows) {
        this.desk = desk;
        this.blows = blows;
    }

    /** Some only get half of it. As always in the rules, it is rounded down. */
    public record Target(BlowId blow, TokenId token, boolean half) {}

    public void execute(CampaignId campaign, MapId id, AccountId who, BlowKind kind, int amount, List<Target> targets) {
        var turn = desk.turnOf(campaign, who);
        var map = turn.open(id);
        for (var target : targets) {
            // Looking for it again, because the same creature can be here twice.
            var creature = turn.ownTokenOn(map, target.token()).creature();
            blows.strike(turn, creature, target.blow(), kind, target.half() ? amount / 2 : amount);
        }
    }

    public void undo(CampaignId campaign, MapId id, AccountId who, List<BlowId> which) {
        var turn = desk.turnOf(campaign, who);
        turn.open(id);
        which.forEach(blow -> blows.undo(turn, blow));
    }
}
