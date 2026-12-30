package io.github.aldepe.taverna.heroes.domain;

import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.Armor;
import io.github.aldepe.taverna.rulebook.Weapon;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Texts;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Something that a character has. It can be from the catalogue, and a magic sword has two things from there: what makes it
 * magic, and which sword it is. Somebody can also write their own weapon or their own armour. Being in use means that they
 * have it on, or in their hands.
 */
public record Belonging(
        UUID id,
        Optional<EntryId> entry,
        Optional<EntryId> base,
        String name,
        int count,
        boolean inUse,
        boolean attuned,
        int bonus,
        Optional<Ability> ability,
        Optional<Double> weight,
        Optional<Weapon> weapon,
        Optional<Armor> armor,
        String notes) {

    static final int MAX_NAME_LENGTH = 120;
    static final int MAX_NOTES_LENGTH = 2000;
    private static final int MOST = 1_000_000;
    private static final int BIGGEST_BONUS = 20;
    private static final int HEAVIEST = 100_000;

    public Belonging {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(entry, "entry");
        Objects.requireNonNull(base, "base");
        Objects.requireNonNull(ability, "ability");
        Objects.requireNonNull(weight, "weight");
        Objects.requireNonNull(weapon, "weapon");
        Objects.requireNonNull(armor, "armor");
        name = Texts.name(name, MAX_NAME_LENGTH, HeroProblem.HERO_NOT_VALID);
        notes = Texts.paragraphs(notes, MAX_NOTES_LENGTH, HeroProblem.TEXT_TOO_LONG);
        if (count < 0
                || count > MOST
                || Math.abs(bonus) > BIGGEST_BONUS
                || weight.filter(kilos -> !(kilos >= 0 && kilos <= HEAVIEST)).isPresent()) {
            throw new RefusedException(HeroProblem.HERO_NOT_VALID);
        }
    }

    /** What it is as a thing, without its magic. */
    public Optional<EntryId> kind() {
        return base.or(() -> entry);
    }
}
