package io.github.aldepe.taverna.encounters.domain;

import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Texts;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * A kind of enemy in an encounter, and how many there are. It has the numbers of a monster, except the ones that the DM
 * has changed. If it is somebody of the story, it has their face. The ones who already have a spot wait for the
 * characters there, and the rest arrive wherever the DM is looking.
 */
public record Enemy(
        EnemyId id,
        EntryId monster,
        Optional<PageId> person,
        String name,
        int count,
        Optional<Integer> hitPoints,
        Optional<Integer> armorClass,
        List<Spot> spots) {

    /** On the map it is followed by a number, and it has to fit under a medal. */
    public static final int MAX_NAME_LENGTH = 36;

    public static final int MOST_ALIKE = 40;

    private static final int MOST_HIT_POINTS = 9999;
    private static final int MOST_ARMOR = 99;

    public Enemy {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(monster, "monster");
        Objects.requireNonNull(person, "person");
        name = Texts.name(name, MAX_NAME_LENGTH, EncounterProblem.ENEMY_NOT_VALID);
        var isWrong = count < 1
                || count > MOST_ALIKE
                || hitPoints.filter(it -> it < 1 || it > MOST_HIT_POINTS).isPresent()
                || armorClass.filter(it -> it < 0 || it > MOST_ARMOR).isPresent();
        if (isWrong) {
            throw new RefusedException(EncounterProblem.ENEMY_NOT_VALID);
        }
        // With fewer of them, the last spots have nobody.
        spots = List.copyOf(spots.subList(0, Math.min(spots.size(), count)));
    }

    /** The names of the catalogue and of the story can be longer. */
    public static Enemy one(EnemyId id, EntryId monster, Optional<PageId> person, String name) {
        var shortName = name.length() > MAX_NAME_LENGTH ? name.substring(0, MAX_NAME_LENGTH - 1) + "…" : name;
        return new Enemy(id, monster, person, shortName, 1, Optional.empty(), Optional.empty(), List.of());
    }

    public Enemy changed(
            String newName, int newCount, Optional<Integer> newHitPoints, Optional<Integer> newArmorClass) {
        return new Enemy(id, monster, person, newName, newCount, newHitPoints, newArmorClass, spots);
    }

    public Enemy waitingAt(List<Spot> newSpots) {
        return new Enemy(id, monster, person, name, count, hitPoints, armorClass, newSpots);
    }
}
