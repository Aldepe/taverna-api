package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.story.domain.Note;
import io.github.aldepe.taverna.story.domain.SeenNote;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** The notes that somebody can read: theirs and the shared ones. For the DM, all of them. */
@UseCase
public class ListNotes {

    private final Scribe scribe;
    private final PageRepositoryPort pages;
    private final NoteRepositoryPort notes;

    ListNotes(Scribe scribe, PageRepositoryPort pages, NoteRepositoryPort notes) {
        this.scribe = scribe;
        this.pages = pages;
        this.notes = notes;
    }

    public List<SeenNote> execute(CampaignId campaign, AccountId who) {
        var viewer = scribe.member(campaign, who);
        var all = notes.in(campaign).stream()
                .filter(note -> note.visibleTo(viewer))
                .toList();
        var shown = pages.readersOf(
                campaign,
                all.stream()
                        .flatMap(note -> Stream.concat(note.page().stream(), note.text().mentions().stream()))
                        .toList());
        return all.stream()
                .map((Note note) -> note.seenBy(viewer, shown))
                .flatMap(Optional::stream)
                .toList();
    }
}
