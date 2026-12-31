package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.tabletop.Figures.Appearance;
import io.github.aldepe.taverna.tabletop.Figures.Figure;
import io.github.aldepe.taverna.tabletop.Figures.Numbers;
import io.github.aldepe.taverna.tabletop.Figures.Points;
import io.github.aldepe.taverna.tabletop.Figures.Update;
import io.github.aldepe.taverna.tabletop.domain.Creature;
import io.github.aldepe.taverna.tabletop.domain.Look;
import io.github.aldepe.taverna.tabletop.domain.Stats;
import java.util.Optional;

/** A character, as the module of the sheets gets to know it. */
final class Portraits {

    private Portraits() {}

    /** As its sheet says that it is now. */
    static Creature after(Update update, Creature creature) {
        return creature.outOfItsSheet(
                toLook(update.look(), creature.look().owner()),
                update.numbers().hitPoints(),
                toStats(update.numbers()));
    }

    static Look toLook(Appearance look, Optional<AccountId> owner) {
        return new Look(look.name(), look.image(), look.emblem(), look.size(), owner);
    }

    static Stats toStats(Numbers numbers) {
        return new Stats(
                Optional.of(numbers.armorClass()), numbers.initiative(), numbers.speed(), numbers.darkvision());
    }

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
