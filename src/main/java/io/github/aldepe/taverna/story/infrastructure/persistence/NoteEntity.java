package io.github.aldepe.taverna.story.infrastructure.persistence;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.story.domain.MarkedText;
import io.github.aldepe.taverna.story.domain.Note;
import io.github.aldepe.taverna.story.domain.NoteId;
import io.github.aldepe.taverna.story.domain.PageId;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Entity
@Table(name = "note")
class NoteEntity {

    @Id
    private UUID id;

    @Column(name = "campaign_id", nullable = false, updatable = false)
    private UUID campaignId;

    @Column(name = "author_id", nullable = false, updatable = false)
    private UUID authorId;

    @Column(name = "page_id", updatable = false)
    private UUID pageId;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String content;

    @Column(nullable = false)
    private String plain;

    @Column(nullable = false)
    private boolean shared;

    @Column(name = "changed_by")
    private UUID changedBy;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;

    @Column(nullable = false)
    private int version;

    /** For Hibernate. */
    protected NoteEntity() {}

    NoteEntity(Note note) {
        this.id = note.id().value();
        this.campaignId = note.campaign().value();
        this.authorId = note.author().value();
        this.pageId = note.page().map(PageId::value).orElse(null);
        edit(note);
    }

    final void edit(Note note) {
        this.title = note.title();
        this.content = note.text().value();
        this.plain = note.text().plain();
        this.shared = note.shared();
        this.changedBy = note.changedBy().map(AccountId::value).orElse(null);
        this.changedAt = note.changedAt();
        this.version = note.version();
    }

    Note toNote() {
        return new Note(
                new NoteId(id),
                new CampaignId(campaignId),
                new AccountId(authorId),
                Optional.ofNullable(pageId).map(PageId::new),
                title,
                new MarkedText(content),
                shared,
                Optional.ofNullable(changedBy).map(AccountId::new),
                changedAt,
                version);
    }
}
