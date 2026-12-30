package io.github.aldepe.taverna.encounters.application;

import io.github.aldepe.taverna.catalogue.Catalogue.Fighter;
import io.github.aldepe.taverna.encounters.domain.Encounter;
import io.github.aldepe.taverna.encounters.domain.Enemy;
import io.github.aldepe.taverna.shared.ImageId;
import java.util.List;
import java.util.Optional;

/** An encounter with what the catalogue says of its enemies, which is what is needed to look at it. */
public record Prepared(Encounter encounter, List<PreparedEnemy> enemies) {

    public Prepared {
        enemies = List.copyOf(enemies);
    }

    /** The face of somebody of the story, or the one that the DM has given to a monster. */
    public record PreparedEnemy(Enemy enemy, Fighter fighter, Optional<ImageId> face) {}
}
