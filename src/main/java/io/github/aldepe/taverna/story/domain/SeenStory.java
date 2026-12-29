package io.github.aldepe.taverna.story.domain;

import java.util.List;

/** The index of a story, with only the pages that somebody knows. */
public record SeenStory(boolean dm, List<SeenCover> covers, SeenStage stage) {

    public SeenStory {
        covers = List.copyOf(covers);
    }
}
