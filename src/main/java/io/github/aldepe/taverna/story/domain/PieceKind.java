package io.github.aldepe.taverna.story.domain;

/** What a page is made of. */
public enum PieceKind {
    /** For the players. In a scene, it is what the DM reads aloud. */
    TEXT,
    /** Only for the DM, whatever happens. */
    NOTE,
    SECRET,
    PICTURE,
    /** Another page: somebody who is here, a letter that is found, a scene that is going to be played. */
    LINK,
    /** What has to be done in a quest. */
    GOAL,
    /** What the DM has to prepare. */
    TASK;

    public boolean canBeShown() {
        return this != NOTE && this != TASK;
    }

    /** They are done one by one, and the page says how many are left. */
    public boolean isAStep() {
        return this == GOAL || this == TASK;
    }
}
