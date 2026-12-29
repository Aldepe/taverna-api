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
    LORE;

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
        return this == PERSON;
    }
}
