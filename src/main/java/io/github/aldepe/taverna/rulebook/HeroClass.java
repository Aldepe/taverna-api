package io.github.aldepe.taverna.rulebook;

import io.github.aldepe.taverna.shared.Emblem;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * A class. The weapons and the armour are kinds of them, and the tools are words. In the columns there is what its table
 * says for each level. The scores are the ones that suit it, in the order of the abilities. A subclass begins in the first
 * of its levels, and gives something else in the others.
 */
public record HeroClass(
        Emblem emblem,
        String likes,
        String complexity,
        int die,
        List<Ability> primary,
        List<Ability> saves,
        SkillChoice skills,
        List<String> weapons,
        List<String> armor,
        String tools,
        String equipment,
        List<Kit> kits,
        Later later,
        List<Integer> scores,
        Map<String, List<String>> columns,
        Optional<Casting> casting,
        List<Integer> subclassLevels,
        List<Trait> traits)
        implements HeroOption {

    public static final int LEVELS = 20;

    /** Without any in particular, any of them. */
    public record SkillChoice(int count, List<Skill> from) {
        public SkillChoice {
            from = List.copyOf(from);
        }
    }

    /** What it gives when it is not the first class of a character. */
    public record Later(List<String> weapons, List<String> armor, int skills, String tools, String text) {
        public Later {
            Objects.requireNonNull(tools, "tools");
            Objects.requireNonNull(text, "text");
            weapons = List.copyOf(weapons);
            armor = List.copyOf(armor);
        }
    }

    public HeroClass {
        Objects.requireNonNull(emblem, "emblem");
        Objects.requireNonNull(skills, "skills");
        Objects.requireNonNull(later, "later");
        Objects.requireNonNull(casting, "casting");
        primary = List.copyOf(primary);
        saves = List.copyOf(saves);
        weapons = List.copyOf(weapons);
        armor = List.copyOf(armor);
        kits = List.copyOf(kits);
        scores = List.copyOf(scores);
        columns = Map.copyOf(columns);
        subclassLevels = List.copyOf(subclassLevels);
        traits = List.copyOf(traits);
    }

    public boolean hasSubclassAt(int level) {
        return !subclassLevels.isEmpty() && level >= subclassLevels.getFirst();
    }

    public String column(String name, int level) {
        var values = columns.getOrDefault(name, List.of());
        return level < 1 || values.size() < level ? "" : values.get(level - 1);
    }
}
