package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.tabletop.Figures.Appearance;
import io.github.aldepe.taverna.tabletop.Figures.Figure;
import io.github.aldepe.taverna.tabletop.Figures.Points;
import io.github.aldepe.taverna.tabletop.domain.Creature;

/** A character, as the module of the sheets gets to know it. */
final class Portraits {

    private Portraits() {}

    static Figure of(Creature creature) {
        var look = creature.look();
        return new Figure(
                creature.id(),
                new Appearance(look.name(), look.image(), look.emblem(), look.size()),
                look.owner(),
                creature.health().map(health -> new Points(health.max(), health.current(), health.temporary())),
                creature.exhaustion(),
                creature.hasSheet());
    }
}
