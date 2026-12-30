package io.github.aldepe.taverna.rulebook;

import io.github.aldepe.taverna.shared.Emblem;
import io.github.aldepe.taverna.shared.EntryId;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** An animal that somebody can turn into, or that can go with them. The size is how many squares it takes up. */
public record Beast(
        EntryId id,
        String name,
        Emblem emblem,
        double size,
        String challenge,
        int hitPoints,
        int armorClass,
        int initiative,
        String speed,
        Map<Ability, Integer> scores,
        Map<Ability, Integer> saves,
        Map<Skill, Integer> skills,
        List<Attack> attacks) {

    /** What it adds to hit and to the damage is already worked out. The dice can be only a number. */
    public record Attack(String name, boolean ranged, String range, int hit, String dice, int damage, String type) {}

    public Beast {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(emblem, "emblem");
        scores = Map.copyOf(scores);
        saves = Map.copyOf(saves);
        skills = Map.copyOf(skills);
        attacks = List.copyOf(attacks);
    }
}
