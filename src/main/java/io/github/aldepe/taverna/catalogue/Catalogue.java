package io.github.aldepe.taverna.catalogue;

import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.Skill;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.Emblem;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.Power;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * For the modules that use what is in the catalogue. Whoever asks has to be the DM of the campaign, and that is something
 * that each module has already looked at. What is not for this person does not exist.
 */
public interface Catalogue {

    enum Kind {
        MONSTER,
        SPELL,
        EQUIPMENT,
        MAGIC_ITEM,
        RULE,
        CLASS,
        SUBCLASS,
        SPECIES,
        BACKGROUND,
        FEAT
    }

    /** What is needed to talk about something without opening its sheet. The face is one of the images of the DM. */
    record Card(EntryId id, Kind kind, String name, Optional<Emblem> emblem, Optional<ImageId> face) {}

    /**
     * What is needed to fight against a monster. The size is how many squares it takes up on each side, and the darkvision
     * how many metres it sees without any light.
     */
    record Fighter(
            Card card,
            double size,
            int hitPoints,
            int armorClass,
            int initiative,
            String speed,
            double darkvision,
            String challenge,
            int experience,
            int experienceInLair,
            Map<Ability, Integer> modifiers,
            Map<Ability, Integer> saves,
            Map<Skill, Integer> skills,
            List<Power> powers,
            List<Power> powersInLair) {

        public Fighter {
            modifiers = Map.copyOf(modifiers);
            saves = Map.copyOf(saves);
            skills = Map.copyOf(skills);
            powers = List.copyOf(powers);
            powersInLair = List.copyOf(powersInLair);
        }
    }

    Card card(EntryId entry, AccountId dm);

    /** Refuses when it is not a monster. */
    Fighter fighter(EntryId monster, AccountId dm);
}
