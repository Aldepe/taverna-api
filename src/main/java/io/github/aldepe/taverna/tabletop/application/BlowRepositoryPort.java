package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.tabletop.domain.Blow;
import io.github.aldepe.taverna.tabletop.domain.BlowId;
import io.github.aldepe.taverna.tabletop.domain.Creature;
import java.util.Optional;

/** Every blow and every cure since the campaign began. They stay when the creature is not there any more. */
public interface BlowRepositoryPort {

    Optional<Blow> find(BlowId id);

    void add(Creature creature, Blow blow);

    void undo(BlowId id);
}
