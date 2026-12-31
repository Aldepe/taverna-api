package io.github.aldepe.taverna.story.domain;

/** What a page of the story is about. */
public enum PageKind {
    ACT,
    CHAPTER,
    SCENE,
    SESSION,
    PERSON,
    PLACE,
    FACTION,
    QUEST,
    ITEM,
    DOCUMENT,
    LORE,
    /** Who they are going to fight against, and where. What is in it is a matter of another module. */
    ENCOUNTER,
    /** A monster that the players have already seen. It comes from the catalogue. */
    CREATURE;

    /** The ones that cannot be in any other are loose. */
    public boolean canBeIn(PageKind parent) {
        return switch (this) {
            case CHAPTER -> parent == ACT;
            case SCENE -> parent == CHAPTER;
            case PLACE -> parent == PLACE;
            default -> false;
        };
    }

    /** Nobody shows a letter line by line. */
    public boolean isShownWhole() {
        return this == DOCUMENT;
    }

    /** Its image is one of the tokens, so that the same face is on the map. */
    public boolean hasAFace() {
        return this == PERSON || this == CREATURE;
    }

    public boolean isOnlyForTheDm() {
        return this == ENCOUNTER;
    }

    /** Where something happens. */
    boolean hasAMap() {
        return this == SCENE || this == ENCOUNTER || this == PLACE;
    }

    /** Nobody writes one from nothing. */
    public boolean comesFromTheCatalogue() {
        return this == CREATURE;
    }

    /** Whoever knows it can also read its sheet in the catalogue. The numbers of a monster are only for the DM. */
    boolean showsItsSheet() {
        return this == ITEM || this == LORE;
    }
}
