package io.github.aldepe.taverna.catalogue.domain;

public enum EntryKind {
    MONSTER,
    SPELL,
    /** Everything that can be bought. */
    EQUIPMENT,
    MAGIC_ITEM,
    RULE;

    /** For a player, there is no bestiary. */
    public boolean isForThePlayers() {
        return this != MONSTER;
    }
}
