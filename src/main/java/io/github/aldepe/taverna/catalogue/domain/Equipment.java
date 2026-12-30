package io.github.aldepe.taverna.catalogue.domain;

import java.util.Map;
import java.util.Objects;

/** Something that can be bought. Weapons, armour and tools have some facts, and everything else has a text. */
public record Equipment(EquipmentCategory category, String cost, String weight, Map<Fact, String> facts, String text)
        implements Sheet {

    public enum Fact {
        DAMAGE,
        PROPERTIES,
        MASTERY,
        ARMOR_CLASS,
        STRENGTH,
        STEALTH,
        /** How long it takes to put it on. */
        DONNING,
        ABILITY,
        USE,
        CRAFT,
        VARIANTS
    }

    public Equipment {
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(cost, "cost");
        Objects.requireNonNull(weight, "weight");
        Objects.requireNonNull(text, "text");
        facts = Map.copyOf(facts);
    }

    @Override
    public EntryKind kind() {
        return EntryKind.EQUIPMENT;
    }

    @Override
    public Facets facets() {
        return Facets.of(category);
    }
}
