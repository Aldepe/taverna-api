package io.github.aldepe.taverna.catalogue.domain;

public enum EntryKind {
    MONSTER,
    SPELL,
    /** Everything that can be bought. */
    EQUIPMENT,
    MAGIC_ITEM,
    RULE,
    CLASS,
    SUBCLASS,
    SPECIES,
    BACKGROUND,
    FEAT;

    /** One of the things that a character is made of. */
    public boolean isOfACharacter() {
        return switch (this) {
            case CLASS, SUBCLASS, SPECIES, BACKGROUND, FEAT -> true;
            case MONSTER, SPELL, EQUIPMENT, MAGIC_ITEM, RULE -> false;
        };
    }

    /** For a player, there is no bestiary. */
    public boolean isForThePlayers() {
        return this != MONSTER;
    }
}
