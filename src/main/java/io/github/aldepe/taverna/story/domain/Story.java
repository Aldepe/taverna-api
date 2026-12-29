package io.github.aldepe.taverna.story.domain;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toMap;

import io.github.aldepe.taverna.shared.Viewer;
import java.util.List;
import java.util.Objects;

/** All the pages of a campaign in their order, with the goals and the tasks that they have. */
public record Story(List<Page> pages, List<Piece> steps, Stage stage) {

    public Story {
        pages = List.copyOf(pages);
        steps = List.copyOf(steps);
        Objects.requireNonNull(stage, "stage");
    }

    public SeenStory seenBy(Viewer viewer) {
        var known = pages.stream().filter(page -> page.visibleTo(viewer)).toList();
        var shown = new Shown(known.stream().collect(toMap(Page::id, Page::readers)));
        var stepsOf = steps.stream().collect(groupingBy(Piece::page));
        return new SeenStory(
                viewer.dm(),
                known.stream()
                        .map(page -> Covers.of(page, stepsOf.getOrDefault(page.id(), List.of()), viewer, shown))
                        .toList(),
                stage.seenBy(viewer, shown));
    }
}
