package io.github.aldepe.taverna.story.domain;

import io.github.aldepe.taverna.shared.PageId;
import java.util.List;

/** Something that somebody was looking for: the page or the note where it is, and the words around it. */
public record Found(Place place, List<Fragment> words) {

    public Found {
        words = List.copyOf(words);
    }

    public sealed interface Place {}

    public record InPage(PageId page) implements Place {}

    public record InNote(NoteId note) implements Place {}

    /** A part of a text. If it is wanted, it is one of the words that were asked for. */
    public record Fragment(String text, boolean wanted) {}
}
