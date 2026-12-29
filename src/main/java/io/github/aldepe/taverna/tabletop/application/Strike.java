package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.BlowId;
import io.github.aldepe.taverna.tabletop.domain.BlowKind;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import io.github.aldepe.taverna.tabletop.domain.TokenId;
import java.util.List;
import java.util.Optional;

/**
 * Takes points away from one creature or from several, or gives them back. Each player does it with their character, and
 * the DM with anybody. The web chooses the identifiers, so a blow that arrives twice only hurts once.
 */
@UseCase
public class Strike {

    private final Desk desk;
    private final Pieces pieces;
    private final CreatureRepositoryPort creatures;
    private final BlowRepositoryPort blows;

    Strike(Desk desk, Pieces pieces, CreatureRepositoryPort creatures, BlowRepositoryPort blows) {
        this.desk = desk;
        this.pieces = pieces;
        this.creatures = creatures;
        this.blows = blows;
    }

    /** Some only get half of it. As always in the rules, it is rounded down. */
    public record Target(BlowId blow, TokenId token, boolean half) {}

    public void execute(CampaignId campaign, MapId id, AccountId who, BlowKind kind, int amount, List<Target> targets) {
        var turn = desk.turnOf(campaign, who);
        var map = turn.open(id);
        for (var target : targets) {
            if (blows.find(target.blow()).isPresent()) {
                continue;
            }
            var creature = turn.ownTokenOn(map, target.token()).creature();
            var struck = creature.struck(target.blow(), kind, target.half() ? amount / 2 : amount, who, turn.now());
            blows.add(creature, struck.blow());
            pieces.save(turn, creature, struck.creature(), Optional.of(struck.blow()));
        }
    }

    /** What is not there any more has nothing to undo. */
    public void undo(CampaignId campaign, MapId id, AccountId who, List<BlowId> which) {
        var turn = desk.turnOf(campaign, who);
        turn.open(id);
        for (var each : which) {
            var blow = blows.find(each).filter(it -> !it.undone());
            var creature = blow.flatMap(it -> creatures.find(it.creature()))
                    .filter(it -> it.campaign().equals(campaign));
            if (creature.isPresent()) {
                if (!turn.viewer().dm() && !creature.get().belongsTo(who)) {
                    throw new RefusedException(TabletopProblem.NOT_YOUR_TOKEN);
                }
                blows.undo(each);
                pieces.save(turn, creature.get(), creature.get().without(blow.get()));
            }
        }
    }
}
