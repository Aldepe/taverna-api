package io.github.aldepe.taverna.story.infrastructure.persistence;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.story.domain.Content;
import io.github.aldepe.taverna.story.domain.MarkedText;
import io.github.aldepe.taverna.story.domain.PageId;
import io.github.aldepe.taverna.story.domain.Piece;
import io.github.aldepe.taverna.story.domain.PieceId;
import io.github.aldepe.taverna.story.domain.PieceKind;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.hibernate.annotations.BatchSize;

@Entity
@Table(name = "piece")
class PieceEntity {

    @Id
    private UUID id;

    @Column(name = "page_id", nullable = false, updatable = false)
    private UUID pageId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private PieceKind kind;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String cue;

    @Column(nullable = false)
    private String content;

    @Column(nullable = false)
    private String plain;

    @Column(name = "link_id", updatable = false)
    private UUID linkId;

    @Column(name = "picture_id", updatable = false)
    private UUID pictureId;

    @Column(nullable = false)
    private boolean done;

    @Embedded
    private ReadersRow readers;

    @ElementCollection
    @CollectionTable(name = "piece_reader", joinColumns = @JoinColumn(name = "piece_id"))
    @Column(name = "account_id")
    @BatchSize(size = 500)
    private Set<UUID> some = new HashSet<>();

    @Column(nullable = false)
    private int place;

    @Column(nullable = false)
    private int version;

    /** For Hibernate. */
    protected PieceEntity() {}

    PieceEntity(Piece piece) {
        this.id = piece.id().value();
        this.pageId = piece.page().value();
        this.kind = piece.kind();
        this.linkId = piece.link().map(PageId::value).orElse(null);
        this.pictureId = piece.picture().map(ImageId::value).orElse(null);
        edit(piece);
    }

    final void edit(Piece piece) {
        var text = piece.content().text();
        this.title = piece.content().title();
        this.cue = piece.content().cue();
        this.content = text.value();
        this.plain = text.plain();
        this.done = piece.done();
        this.readers = ReadersRow.of(piece.readers());
        this.place = piece.place();
        this.version = piece.version();
        var newSome = piece.readers().some().stream().map(AccountId::value).collect(Collectors.toSet());
        if (!some.equals(newSome)) {
            some.clear();
            some.addAll(newSome);
        }
    }

    Piece toPiece() {
        return new Piece(
                new PieceId(id),
                new PageId(pageId),
                kind,
                new Content(title, cue, new MarkedText(content)),
                Optional.ofNullable(linkId).map(PageId::new),
                Optional.ofNullable(pictureId).map(ImageId::new),
                done,
                readers.toReaders(some),
                place,
                version);
    }
}
