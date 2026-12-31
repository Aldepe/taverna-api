package io.github.aldepe.taverna.story.domain;

import io.github.aldepe.taverna.shared.Reason;

public enum StoryProblem implements Reason {
    PAGE_NOT_FOUND(Kind.NOT_FOUND, "There is no such page, or it is not for whoever is asking."),
    PAGE_NOT_VALID(Kind.NOT_ACCEPTABLE, "A page of this kind cannot have that, or cannot be there."),
    PAGE_TITLE_NOT_VALID(Kind.NOT_ACCEPTABLE, "The title of a page needs between 1 and 120 characters."),
    PAGE_CHANGED(Kind.CONFLICT, "Somebody has changed the page since it was opened."),
    TAGS_NOT_VALID(Kind.NOT_ACCEPTABLE, "A page can have up to 12 tags, of up to 30 characters each."),
    TOO_MANY_PAGES(Kind.CONFLICT, "The campaign cannot have more pages. Some have to be deleted first."),
    PIECE_NOT_FOUND(Kind.NOT_FOUND, "There is no such piece in this page."),
    PIECE_NOT_VALID(Kind.NOT_ACCEPTABLE, "A piece of this kind needs something else, or its title is too long."),
    PIECE_CHANGED(Kind.CONFLICT, "Somebody has changed this piece since it was opened."),
    TEXT_TOO_LONG(Kind.NOT_ACCEPTABLE, "A text can have up to 8000 characters."),
    TOO_MANY_PIECES(Kind.CONFLICT, "The page cannot have more pieces. Another page can continue it."),
    NEVER_SHOWN(Kind.NOT_ACCEPTABLE, "The notes and the tasks of the DM are never shown."),
    READER_NOT_FOUND(Kind.NOT_FOUND, "Something can only be shown to the players of the campaign."),
    NOT_A_SCENE(Kind.NOT_ACCEPTABLE, "Only a scene can be on the screen of everybody."),
    NOT_A_SESSION(Kind.NOT_ACCEPTABLE, "Only a session can be played."),
    NOTE_NOT_FOUND(Kind.NOT_FOUND, "There is no such note, or it is not for whoever is asking."),
    NOTE_TITLE_NOT_VALID(Kind.NOT_ACCEPTABLE, "The title of a note can have up to 120 characters."),
    NOTE_CHANGED(Kind.CONFLICT, "Somebody else has changed the note since it was opened."),
    NOT_YOUR_NOTE(Kind.NOT_ALLOWED, "This note belongs to somebody else."),
    TOO_MANY_NOTES(Kind.CONFLICT, "Nobody can have more than 300 notes in a campaign."),
    TIE_NOT_FOUND(Kind.NOT_FOUND, "There is no such tie, or it is not for whoever is asking."),
    TIE_NOT_VALID(
            Kind.NOT_ACCEPTABLE, "A tie goes from one thing to another one, and says it with up to 60 characters."),
    TIE_END_NOT_FOUND(Kind.NOT_FOUND, "The campaign has no such character."),
    TIE_CHANGED(Kind.CONFLICT, "Somebody has changed the tie since it was opened."),
    NOT_YOUR_TIE(Kind.NOT_ALLOWED, "A player only writes the ties of their own character."),
    TOO_MANY_TIES(Kind.CONFLICT, "Nobody can write more than 1000 ties in a campaign.");

    private final Kind kind;
    private final String explanation;

    StoryProblem(Kind kind, String explanation) {
        this.kind = kind;
        this.explanation = explanation;
    }

    @Override
    public Kind kind() {
        return kind;
    }

    @Override
    public String explanation() {
        return explanation;
    }
}
