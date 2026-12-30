package io.github.aldepe.taverna.rulebook;

import io.github.aldepe.taverna.shared.Emblem;
import io.github.aldepe.taverna.shared.EntryId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * What a character was before. It raises some of these abilities, and gives a feat. In the feat there can be something
 * already decided, such as the list of the cleric. The ones of the old rules do not say which feat, nor which abilities.
 */
public record Background(
        Emblem emblem,
        List<Ability> abilities,
        Optional<EntryId> feat,
        String featOption,
        List<Skill> skills,
        String tools,
        String equipment,
        List<Kit> kits,
        List<Trait> traits)
        implements HeroOption {

    public Background {
        Objects.requireNonNull(emblem, "emblem");
        Objects.requireNonNull(feat, "feat");
        Objects.requireNonNull(featOption, "featOption");
        Objects.requireNonNull(tools, "tools");
        Objects.requireNonNull(equipment, "equipment");
        abilities = List.copyOf(abilities);
        skills = List.copyOf(skills);
        kits = List.copyOf(kits);
        traits = List.copyOf(traits);
    }
}
