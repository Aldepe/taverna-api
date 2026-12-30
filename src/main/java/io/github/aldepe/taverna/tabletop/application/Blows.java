package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.Helper;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.tabletop.domain.BlowId;
import io.github.aldepe.taverna.tabletop.domain.BlowKind;
import io.github.aldepe.taverna.tabletop.domain.Creature;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import java.util.Optional;

/** Gives the points and takes them away, and remembers each time to be able to undo it. */
@Helper
final class Blows {

    private final Pieces pieces;
    private final CreatureRepositoryPort creatures;
    private final BlowRepositoryPort blows;

    Blows(Pieces pieces, CreatureRepositoryPort creatures, BlowRepositoryPort blows) {
        this.pieces = pieces;
        this.creatures = creatures;
        this.blows = blows;
    }

    /** One that had already arrived does nothing. */
    void strike(Desk.Turn turn, Creature creature, BlowId id, BlowKind kind, int amount) {
        if (blows.find(id).isPresent()) {
            return;
        }
        var struck = creature.struck(id, kind, amount, turn.viewer().account(), turn.now());
        blows.add(creature, struck.blow());
        pieces.save(turn, creature, struck.creature(), Optional.of(struck.blow()));
    }

    /** What is not there any more has nothing to undo. */
    void undo(Desk.Turn turn, BlowId id) {
        var blow = blows.find(id).filter(it -> !it.undone());
        var creature = blow.flatMap(it -> creatures.find(it.creature()))
                .filter(it -> it.campaign().equals(turn.table().campaign()));
        if (creature.isEmpty()) {
            return;
        }
        if (!turn.viewer().dm() && !creature.get().belongsTo(turn.viewer().account())) {
            throw new RefusedException(TabletopProblem.NOT_YOUR_TOKEN);
        }
        blows.undo(id);
        pieces.save(turn, creature.get(), creature.get().without(blow.get()));
    }
}
