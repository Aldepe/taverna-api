package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.archive.Trash;
import io.github.aldepe.taverna.archive.Trash.Discard;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Deletable;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.shared.Viewer;
import io.github.aldepe.taverna.story.domain.MarkedText;
import io.github.aldepe.taverna.story.domain.Note;
import io.github.aldepe.taverna.story.domain.NoteId;
import io.github.aldepe.taverna.story.domain.StoryEvent.NoteChanged;
import io.github.aldepe.taverna.story.domain.StoryProblem;
import java.util.Optional;
import java.util.stream.Stream;

/** What each one writes for themselves, or for everybody at the table. */
@UseCase
public class WriteNotes {

    static final int MAX_NOTES = 300;

    private final Scribe scribe;
    private final PageRepositoryPort pages;
    private final StageRepositoryPort stages;
    private final NoteRepositoryPort notes;
    private final StoryEventsPort events;
    private final Trash trash;

    WriteNotes(
            Scribe scribe,
            PageRepositoryPort pages,
            StageRepositoryPort stages,
            NoteRepositoryPort notes,
            StoryEventsPort events,
            Trash trash) {
        this.scribe = scribe;
        this.pages = pages;
        this.stages = stages;
        this.notes = notes;
        this.events = events;
        this.trash = trash;
    }

    /** What is written in a note. */
    public record Writing(String title, MarkedText text, boolean shared) {}

    /** It can be about a page that this person knows. Sending it twice adds only one. */
    public void add(CampaignId campaign, AccountId who, NoteId id, Optional<PageId> about, Writing what) {
        var viewer = turnOf(campaign, who);
        if (notes.find(campaign, id).isPresent()) {
            return;
        }
        if (about.map(page -> scribe.page(campaign, page))
                .filter(page -> !page.visibleTo(viewer))
                .isPresent()) {
            throw new RefusedException(StoryProblem.PAGE_NOT_FOUND);
        }
        if (notes.count(campaign, who) >= MAX_NOTES) {
            throw new RefusedException(StoryProblem.TOO_MANY_NOTES);
        }
        var note = new Note(
                id, campaign, who, about, what.title(), what.text(), what.shared(), Optional.of(who), scribe.now(), 0);
        notes.add(note);
        tell(Optional.empty(), Optional.of(note));
    }

    /** The version is the one that was on the screen, so that nobody undoes what they have not seen. */
    public void change(CampaignId campaign, AccountId who, NoteId id, Writing what, int version) {
        var viewer = turnOf(campaign, who);
        var note = note(campaign, id, viewer);
        if (!note.obeys(viewer)) {
            throw new RefusedException(StoryProblem.NOT_YOUR_NOTE);
        }
        if (note.version() != version) {
            throw new RefusedException(StoryProblem.NOTE_CHANGED);
        }
        var changed = note.changed(who, scribe.now(), what.title(), what.text(), what.shared());
        notes.save(changed);
        tell(Optional.of(note), Optional.of(changed));
    }

    /** Its author can, and the DM too if it is of everybody. */
    public void delete(CampaignId campaign, AccountId who, NoteId id) {
        var viewer = turnOf(campaign, who);
        var note = note(campaign, id, viewer);
        if (!note.isOf(who) && !(viewer.dm() && note.shared())) {
            throw new RefusedException(StoryProblem.NOT_YOUR_NOTE);
        }
        trash.keeping(Discard.of(campaign, who, Deletable.NOTE, id.value(), note.name()), () -> notes.delete(id));
        tell(Optional.of(note), Optional.empty());
    }

    private Viewer turnOf(CampaignId campaign, AccountId who) {
        var viewer = scribe.member(campaign, who);
        stages.hold(campaign);
        return viewer;
    }

    private Note note(CampaignId campaign, NoteId id, Viewer viewer) {
        return notes.find(campaign, id)
                .filter(note -> note.visibleTo(viewer))
                .orElseThrow(() -> new RefusedException(StoryProblem.NOTE_NOT_FOUND));
    }

    private void tell(Optional<Note> before, Optional<Note> after) {
        var campaign = before.or(() -> after).orElseThrow().campaign();
        var pointedAt = Stream.concat(before.stream(), after.stream())
                .flatMap(note -> Stream.concat(note.page().stream(), note.text().mentions().stream()))
                .toList();
        events.publish(new NoteChanged(before, after, pages.readersOf(campaign, pointedAt)));
    }
}
