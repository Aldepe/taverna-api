package io.github.aldepe.taverna.story.domain;

import io.github.aldepe.taverna.shared.Texts;
import java.util.Objects;

/** What is written in a piece. The cue tells the DM when it comes, such as "if they ask about the light". */
public record Content(String title, String cue, MarkedText text) {

    public static final int MAX_LINE_LENGTH = 200;
    public static final Content EMPTY = new Content("", "", MarkedText.EMPTY);

    public Content {
        Objects.requireNonNull(text, "text");
        title = line(title);
        cue = line(cue);
    }

    private static String line(String text) {
        return text.isBlank() ? "" : Texts.name(text, MAX_LINE_LENGTH, StoryProblem.PIECE_NOT_VALID);
    }
}
