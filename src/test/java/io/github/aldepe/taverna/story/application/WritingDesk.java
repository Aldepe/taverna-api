package io.github.aldepe.taverna.story.application;

import static java.util.stream.Collectors.toMap;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.campaigns.Seat;
import io.github.aldepe.taverna.catalogue.Catalogue;
import io.github.aldepe.taverna.images.ImageLibrary;
import io.github.aldepe.taverna.live.Listener;
import io.github.aldepe.taverna.live.Listeners;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.Emblem;
import io.github.aldepe.taverna.shared.Enamel;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.Reason;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Viewer;
import io.github.aldepe.taverna.story.domain.Note;
import io.github.aldepe.taverna.story.domain.NoteId;
import io.github.aldepe.taverna.story.domain.Page;
import io.github.aldepe.taverna.story.domain.PageKind;
import io.github.aldepe.taverna.story.domain.Piece;
import io.github.aldepe.taverna.story.domain.PieceId;
import io.github.aldepe.taverna.story.domain.PieceKind;
import io.github.aldepe.taverna.story.domain.Shown;
import io.github.aldepe.taverna.story.domain.Stage;
import io.github.aldepe.taverna.story.domain.StoryEvent;
import io.github.aldepe.taverna.story.domain.StoryNews;
import io.github.aldepe.taverna.story.domain.Subject;
import io.github.aldepe.taverna.story.domain.Tie;
import io.github.aldepe.taverna.story.domain.TieId;
import io.github.aldepe.taverna.tabletop.Figures;
import io.github.aldepe.taverna.tabletop.Figures.Appearance;
import io.github.aldepe.taverna.tabletop.Figures.Figure;
import java.lang.reflect.Proxy;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/** A story for the tests of the rules: a campaign with its DM and two players, and everything in memory. */
final class WritingDesk {

    static final AccountId DM = AccountId.random();
    static final AccountId JON = AccountId.random();
    static final AccountId LUCIA = AccountId.random();
    static final AccountId STRANGER = AccountId.random();

    /** Stand for the ones of the other modules, which this one does not know. */
    enum Others implements Reason {
        NOT_FOUND(Kind.NOT_FOUND),
        ONLY_THE_DM(Kind.NOT_ALLOWED);

        private final Kind kind;

        Others(Kind kind) {
            this.kind = kind;
        }

        @Override
        public Kind kind() {
            return kind;
        }

        @Override
        public String explanation() {
            return name();
        }
    }

    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-29T18:00:00Z"), ZoneOffset.UTC);

    final CampaignId campaign = CampaignId.random();
    final Seats seats = new Seats();
    final Pages pages = new Pages();
    final Pieces pieces = new Pieces();
    final Stages stages = new Stages();
    final Notes notes = new Notes();
    final Ties ties = new Ties();
    final Characters characters = new Characters();
    final Images images = new Images();
    final Entries entries = new Entries();
    final Set<AccountId> here = new HashSet<>();
    /** What has been told, before deciding who can know it. */
    final List<StoryEvent> told = new ArrayList<>();

    final Scribe scribe = new Scribe(seats, pages, pieces, stages, told::add, CLOCK);
    final Curtain curtain = new Curtain(seats, pages, pieces, CLOCK);

    /** What has been told, as it gets to this person. */
    List<StoryNews> heardBy(AccountId who) {
        var viewer = new Viewer(who, who.equals(DM));
        return told.stream()
                .<StoryNews>flatMap(event -> event.seenBy(viewer).stream())
                .toList();
    }

    static final class Seats implements CampaignSeats {

        final List<Seat> all =
                new ArrayList<>(List.of(new Seat(DM, true), new Seat(JON, false), new Seat(LUCIA, false)));

        @Override
        public Seat asMember(CampaignId campaign, AccountId account) {
            return all.stream()
                    .filter(seat -> seat.account().equals(account))
                    .findFirst()
                    .orElseThrow(() -> new RefusedException(Others.NOT_FOUND));
        }

        @Override
        public Seat asDm(CampaignId campaign, AccountId account) {
            var seat = asMember(campaign, account);
            if (!seat.dm()) {
                throw new RefusedException(Others.ONLY_THE_DM);
            }
            return seat;
        }

        @Override
        public List<Seat> in(CampaignId campaign) {
            return List.copyOf(all);
        }
    }

    /** What there is in the catalogue. The monsters fight with the least that they can. */
    static final class Entries implements Catalogue {

        final Map<EntryId, Card> all = new HashMap<>();

        EntryId add(Kind kind, String name) {
            return add(kind, name, Optional.empty());
        }

        EntryId add(Kind kind, String name, Optional<ImageId> face) {
            var id = new EntryId(UUID.randomUUID());
            var emblem = Optional.of(new Emblem("goblin-head", Enamel.BLUE)).filter(it -> kind == Kind.MONSTER);
            all.put(id, new Card(id, kind, name, emblem, face));
            return id;
        }

        @Override
        public Card card(EntryId entry, AccountId dm) {
            return Optional.ofNullable(all.get(entry)).orElseThrow(() -> new RefusedException(Others.NOT_FOUND));
        }

        @Override
        public Fighter fighter(EntryId monster, AccountId dm) {
            var card = card(monster, dm);
            if (card.kind() != Kind.MONSTER) {
                throw new RefusedException(Others.NOT_FOUND);
            }
            return new Fighter(
                    card, 1, 1, 10, 0, "", 0, "0", 10, 10, Map.of(), Map.of(), Map.of(), List.of(), List.of());
        }
    }

    final class Pages implements PageRepositoryPort {

        private final Map<PageId, Page> saved = new LinkedHashMap<>();

        @Override
        public Optional<Page> about(CampaignId campaign, EntryId entry, PageKind kind) {
            return saved.values().stream()
                    .filter(page -> page.kind() == kind
                            && page.subject().flatMap(Subject::entry).equals(Optional.of(entry)))
                    .findFirst();
        }

        @Override
        public Optional<Page> find(CampaignId campaign, PageId id) {
            return Optional.ofNullable(saved.get(id))
                    .filter(page -> page.campaign().equals(campaign));
        }

        @Override
        public List<Page> in(CampaignId campaign) {
            return saved.values().stream()
                    .filter(page -> page.campaign().equals(campaign))
                    .sorted(Comparator.comparing(this::path))
                    .toList();
        }

        /** As in the database: what is in an act or in a chapter goes before what is loose. */
        private String path(Page page) {
            return page.parent().map(saved::get).map(this::path).orElse("9") + " %03d".formatted(page.place());
        }

        @Override
        public List<Page> in(CampaignId campaign, PageKind kind) {
            return in(campaign).stream().filter(page -> page.kind() == kind).toList();
        }

        @Override
        public List<Page> row(CampaignId campaign, PageKind kind, Optional<PageId> parent) {
            return in(campaign).stream()
                    .filter(page -> page.kind() == kind && page.parent().equals(parent))
                    .toList();
        }

        @Override
        public List<Page> inside(PageId parent) {
            return saved.values().stream()
                    .filter(page -> page.parent().equals(Optional.of(parent)))
                    .toList();
        }

        @Override
        public Shown readersOf(CampaignId campaign, Collection<PageId> which) {
            return new Shown(in(campaign).stream()
                    .filter(page -> which.contains(page.id()))
                    .collect(toMap(Page::id, Page::readers)));
        }

        @Override
        public int count(CampaignId campaign) {
            return in(campaign).size();
        }

        @Override
        public void add(Page page) {
            saved.put(page.id(), page);
        }

        @Override
        public void save(Page page) {
            saved.replace(page.id(), page);
        }

        @Override
        public void delete(PageId id) {
            saved.remove(id);
            pieces.saved
                    .values()
                    .removeIf(piece -> piece.page().equals(id) || piece.link().equals(Optional.of(id)));
        }

        @Override
        public void forget(CampaignId campaign, AccountId reader) {
            throw new UnsupportedOperationException("The database does this one");
        }

        @Override
        public boolean shows(ImageId image, AccountId player) {
            throw new UnsupportedOperationException("The database answers this one");
        }
    }

    final class Pieces implements PieceRepositoryPort {

        private final Map<PieceId, Piece> saved = new LinkedHashMap<>();

        @Override
        public Optional<Piece> find(PieceId id) {
            return Optional.ofNullable(saved.get(id));
        }

        @Override
        public List<Piece> of(PageId page) {
            return saved.values().stream()
                    .filter(piece -> piece.page().equals(page))
                    .sorted(Comparator.comparing(Piece::place))
                    .toList();
        }

        @Override
        public List<Piece> in(CampaignId campaign, Set<PieceKind> kinds) {
            return saved.values().stream()
                    .filter(piece -> kinds.contains(piece.kind()))
                    .toList();
        }

        @Override
        public List<Piece> pointingAt(CampaignId campaign, PageId page) {
            return saved.values().stream()
                    .filter(piece -> piece.link().equals(Optional.of(page))
                            || piece.content().text().mentions().contains(page))
                    .toList();
        }

        @Override
        public List<Piece> pointing(CampaignId campaign) {
            return List.copyOf(saved.values());
        }

        @Override
        public void add(Piece piece) {
            saved.put(piece.id(), piece);
        }

        @Override
        public void save(Piece piece) {
            saved.replace(piece.id(), piece);
        }

        @Override
        public void delete(PieceId id) {
            saved.remove(id);
        }
    }

    static final class Stages implements StageRepositoryPort {

        private final Map<CampaignId, Stage> saved = new HashMap<>();
        private final Map<PageId, Set<AccountId>> guests = new HashMap<>();

        @Override
        public Stage read(CampaignId campaign) {
            return saved.getOrDefault(campaign, Stage.empty(campaign));
        }

        @Override
        public Stage hold(CampaignId campaign) {
            return read(campaign);
        }

        @Override
        public void save(Stage stage) {
            saved.put(stage.campaign(), stage);
        }

        @Override
        public Set<AccountId> guestsOf(PageId session) {
            return Set.copyOf(guests.getOrDefault(session, Set.of()));
        }

        @Override
        public void welcome(PageId session, AccountId guest) {
            guests.computeIfAbsent(session, same -> new LinkedHashSet<>()).add(guest);
        }
    }

    static final class Notes implements NoteRepositoryPort {

        private final Map<NoteId, Note> saved = new LinkedHashMap<>();

        @Override
        public Optional<Note> find(CampaignId campaign, NoteId id) {
            return Optional.ofNullable(saved.get(id))
                    .filter(note -> note.campaign().equals(campaign));
        }

        @Override
        public List<Note> in(CampaignId campaign) {
            return List.copyOf(saved.values());
        }

        @Override
        public int count(CampaignId campaign, AccountId author) {
            return (int)
                    saved.values().stream().filter(note -> note.isOf(author)).count();
        }

        @Override
        public void add(Note note) {
            saved.put(note.id(), note);
        }

        @Override
        public void save(Note note) {
            saved.replace(note.id(), note);
        }

        @Override
        public void delete(NoteId id) {
            saved.remove(id);
        }
    }

    static final class Ties implements TieRepositoryPort {

        private final Map<TieId, Tie> saved = new LinkedHashMap<>();

        @Override
        public Optional<Tie> find(CampaignId campaign, TieId id) {
            return Optional.ofNullable(saved.get(id));
        }

        @Override
        public List<Tie> in(CampaignId campaign) {
            return List.copyOf(saved.values());
        }

        @Override
        public int count(CampaignId campaign, AccountId author) {
            return (int) saved.values().stream().filter(tie -> tie.isOf(author)).count();
        }

        @Override
        public void add(Tie tie) {
            saved.put(tie.id(), tie);
        }

        @Override
        public void save(Tie tie) {
            saved.replace(tie.id(), tie);
        }

        @Override
        public void delete(TieId id) {
            saved.remove(id);
        }

        @Override
        public void forget(CampaignId campaign, AccountId reader) {
            throw new UnsupportedOperationException("The database does this one");
        }
    }

    /** The ones that somebody plays with. The story only asks whose they are. */
    static final class Characters {

        private final Map<CreatureId, Figure> all = new HashMap<>();

        final Figures figures = (Figures) Proxy.newProxyInstance(
                Figures.class.getClassLoader(), new Class<?>[] {Figures.class}, (proxy, method, arguments) -> {
                    if (method.getName().equals("find")) {
                        return Optional.ofNullable(all.get((CreatureId) arguments[1]));
                    }
                    throw new UnsupportedOperationException(method.getName());
                });

        CreatureId of(AccountId player, String name) {
            var id = new CreatureId(UUID.randomUUID());
            var look = new Appearance(name, Optional.empty(), Optional.empty(), 1);
            all.put(id, new Figure(id, look, Optional.of(player), Optional.empty(), 0, true));
            return id;
        }
    }

    static final class Images implements ImageLibrary {

        final List<ImageId> ofTokens = new ArrayList<>();
        final List<ImageId> deleted = new ArrayList<>();
        final Map<ImageId, ImageId> copies = new HashMap<>();

        @Override
        public MapImage keepMap(CampaignId campaign, String name, byte[] image, byte[] small) {
            throw new UnsupportedOperationException("A story has no maps");
        }

        @Override
        public ImageId keepPicture(CampaignId campaign, String name, byte[] image, byte[] small) {
            return ImageId.random();
        }

        @Override
        public ImageId keepFace(AccountId owner, String name, byte[] image) {
            throw new UnsupportedOperationException("A story has no monsters");
        }

        /** The one of the campaign is another one. */
        @Override
        public ImageId keepToken(CampaignId campaign, String name, byte[] image) {
            throw new UnsupportedOperationException("Nobody here has a portrait");
        }

        @Override
        public ImageId faceIn(CampaignId campaign, ImageId face) {
            return copies.computeIfAbsent(face, original -> ImageId.random());
        }

        @Override
        public void checkToken(CampaignId campaign, ImageId image) {
            if (!ofTokens.contains(image)) {
                throw new RefusedException(Others.NOT_FOUND);
            }
        }

        @Override
        public void delete(ImageId image) {
            deleted.add(image);
        }
    }

    final Listeners listeners = new Listeners() {
        @Override
        public Set<AccountId> here(CampaignId campaign) {
            return Set.copyOf(here);
        }

        @Override
        public void tell(CampaignId campaign, Function<Listener, Optional<?>> message) {
            throw new UnsupportedOperationException("The events are kept in a list");
        }
    };
}
