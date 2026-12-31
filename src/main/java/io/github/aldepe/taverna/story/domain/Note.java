package io.github.aldepe.taverna.story.domain;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Texts;
import io.github.aldepe.taverna.shared.Viewer;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * Something that somebody writes for themselves, maybe about a page. The DM can read all of them. When it is shared, it
 * is of everybody at the table: they can read it and change it.
 */
public record Note(
        NoteId id,
        CampaignId campaign,
        AccountId author,
        Optional<PageId> page,
        String title,
        MarkedText text,
        boolean shared,
        Optional<AccountId> changedBy,
        Instant changedAt,
        int version) {

    private static final int BEGINNING = 80;

    public Note {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(campaign, "campaign");
        Objects.requireNonNull(author, "author");
        Objects.requireNonNull(page, "page");
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(changedBy, "changedBy");
        Objects.requireNonNull(changedAt, "changedAt");
        title = title.isBlank() ? "" : Texts.name(title, Cover.MAX_TITLE_LENGTH, StoryProblem.NOTE_TITLE_NOT_VALID);
    }

    public Note changed(AccountId by, Instant now, String newTitle, MarkedText newText, boolean sharedNow) {
        if (sharedNow != shared && !isOf(by)) {
            throw new RefusedException(StoryProblem.NOT_YOUR_NOTE);
        }
        return new Note(id, campaign, author, page, newTitle, newText, sharedNow, Optional.of(by), now, version + 1);
    }

    /** Its title, or how it begins when it does not have one. */
    public String name() {
        return title.isEmpty() ? text.beginning(BEGINNING) : title;
    }

    public boolean isOf(AccountId account) {
        return author.equals(account);
    }

    public boolean visibleTo(Viewer viewer) {
        return viewer.dm() || shared || isOf(viewer.account());
    }

    /** The DM reads the notes of the players, but does not write in them unless they are shared. */
    public boolean obeys(Viewer viewer) {
        return shared || isOf(viewer.account());
    }

    public Optional<SeenNote> seenBy(Viewer viewer, Shown shown) {
        if (!visibleTo(viewer)) {
            return Optional.empty();
        }
        return Optional.of(new SeenNote(
                id,
                author,
                page.filter(it -> shown.to(viewer, it)),
                title,
                text.pointingOnlyAt(it -> shown.to(viewer, it)),
                shared,
                changedBy,
                changedAt,
                version));
    }
}
