package io.github.aldepe.taverna.story.infrastructure.persistence;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Emblem;
import io.github.aldepe.taverna.shared.Enamel;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.story.domain.Cover;
import io.github.aldepe.taverna.story.domain.Focus;
import io.github.aldepe.taverna.story.domain.Page;
import io.github.aldepe.taverna.story.domain.PageKind;
import io.github.aldepe.taverna.story.domain.PageStatus;
import io.github.aldepe.taverna.story.domain.Subject;
import io.github.aldepe.taverna.story.domain.Weather;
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
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.hibernate.annotations.BatchSize;

/** The changes of a story wait for each other, so nobody else can be saving the same one. */
@Entity
@Table(name = "page")
class PageEntity {

    private static final String BETWEEN_TAGS = "\n";

    @Id
    private UUID id;

    @Column(name = "campaign_id", nullable = false, updatable = false)
    private UUID campaignId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private PageKind kind;

    @Column(nullable = false)
    private String title;

    @Column(name = "players_title", nullable = false)
    private String playersTitle;

    @Column(nullable = false)
    private String tags;

    @Enumerated(EnumType.STRING)
    private PageStatus status;

    @Column(name = "map_id")
    private UUID mapId;

    @Enumerated(EnumType.STRING)
    private Weather weather;

    @Column(name = "held_on")
    private LocalDate heldOn;

    @Column(name = "picture_id")
    private UUID pictureId;

    @Column(name = "focus_x", nullable = false)
    private int focusX;

    @Column(name = "focus_y", nullable = false)
    private int focusY;

    @Column(name = "parent_id")
    private UUID parentId;

    @Column(nullable = false)
    private int place;

    @Column(name = "entry_id")
    private UUID entryId;

    @Column
    private String drawing;

    @Enumerated(EnumType.STRING)
    private Enamel enamel;

    @Embedded
    private ReadersRow readers;

    /** Reading an index asks for the ones of all its pages at once. */
    @ElementCollection
    @CollectionTable(name = "page_reader", joinColumns = @JoinColumn(name = "page_id"))
    @Column(name = "account_id")
    @BatchSize(size = 500)
    private Set<UUID> some = new HashSet<>();

    @Column(nullable = false)
    private int version;

    /** For Hibernate. */
    protected PageEntity() {}

    PageEntity(Page page) {
        this.id = page.id().value();
        this.campaignId = page.campaign().value();
        this.kind = page.kind();
        edit(page);
    }

    final void edit(Page page) {
        var cover = page.cover();
        this.title = cover.title();
        this.playersTitle = cover.playersTitle();
        this.tags = String.join(BETWEEN_TAGS, cover.tags());
        this.status = cover.status().orElse(null);
        this.mapId = cover.map().map(MapId::value).orElse(null);
        this.weather = cover.weather().orElse(null);
        this.heldOn = cover.heldOn().orElse(null);
        this.focusX = cover.focus().x();
        this.focusY = cover.focus().y();
        this.pictureId = page.picture().map(ImageId::value).orElse(null);
        this.parentId = page.parent().map(PageId::value).orElse(null);
        this.place = page.place();
        this.readers = ReadersRow.of(page.readers());
        this.version = page.version();
        this.entryId =
                page.subject().flatMap(Subject::entry).map(EntryId::value).orElse(null);
        var emblem = page.subject().flatMap(Subject::emblem);
        this.drawing = emblem.map(Emblem::drawing).orElse(null);
        this.enamel = emblem.map(Emblem::enamel).orElse(null);
        var newSome = page.readers().some().stream().map(AccountId::value).collect(Collectors.toSet());
        if (!some.equals(newSome)) {
            some.clear();
            some.addAll(newSome);
        }
    }

    private Optional<Subject> subject() {
        var entry = Optional.ofNullable(entryId).map(EntryId::new);
        var emblem = Optional.ofNullable(drawing).map(it -> new Emblem(it, enamel));
        return entry.isEmpty() && emblem.isEmpty() ? Optional.empty() : Optional.of(new Subject(entry, emblem));
    }

    Page toPage() {
        return new Page(
                new PageId(id),
                new CampaignId(campaignId),
                kind,
                new Cover(
                        title,
                        playersTitle,
                        tags.lines().toList(),
                        Optional.ofNullable(status),
                        Optional.ofNullable(mapId).map(MapId::new),
                        Optional.ofNullable(weather),
                        Optional.ofNullable(heldOn),
                        new Focus(focusX, focusY)),
                Optional.ofNullable(pictureId).map(ImageId::new),
                Optional.ofNullable(parentId).map(PageId::new),
                place,
                readers.toReaders(some),
                subject(),
                version);
    }
}
