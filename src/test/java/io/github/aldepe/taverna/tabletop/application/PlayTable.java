package io.github.aldepe.taverna.tabletop.application;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.campaigns.Seat;
import io.github.aldepe.taverna.dice.DiceTray;
import io.github.aldepe.taverna.dice.QuietDice;
import io.github.aldepe.taverna.images.ImageLibrary;
import io.github.aldepe.taverna.rulebook.Portion;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.Area;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.Reason;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.RollId;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.shared.Viewer;
import io.github.aldepe.taverna.tabletop.FigureChanges;
import io.github.aldepe.taverna.tabletop.Figures.Figure;
import io.github.aldepe.taverna.tabletop.Figures.Numbers;
import io.github.aldepe.taverna.tabletop.Figures.Update;
import io.github.aldepe.taverna.tabletop.domain.BattleMap;
import io.github.aldepe.taverna.tabletop.domain.Blow;
import io.github.aldepe.taverna.tabletop.domain.BlowId;
import io.github.aldepe.taverna.tabletop.domain.Combat;
import io.github.aldepe.taverna.tabletop.domain.Creature;
import io.github.aldepe.taverna.tabletop.domain.Drawing;
import io.github.aldepe.taverna.tabletop.domain.DrawingId;
import io.github.aldepe.taverna.tabletop.domain.Fighter;
import io.github.aldepe.taverna.tabletop.domain.Fog;
import io.github.aldepe.taverna.tabletop.domain.GameTable;
import io.github.aldepe.taverna.tabletop.domain.OpenMap;
import io.github.aldepe.taverna.tabletop.domain.TableEvent;
import io.github.aldepe.taverna.tabletop.domain.TableNews;
import io.github.aldepe.taverna.tabletop.domain.TableNews.CharacterGone;
import io.github.aldepe.taverna.tabletop.domain.TableNews.CharacterSeen;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import io.github.aldepe.taverna.tabletop.domain.Token;
import io.github.aldepe.taverna.tabletop.domain.Wall;
import io.github.aldepe.taverna.tabletop.domain.WallId;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/** A table for the tests of the rules: a campaign with its DM and two players, and everything in memory. */
final class PlayTable {

    static final AccountId DM = AccountId.random();
    static final AccountId JON = AccountId.random();
    static final AccountId LUCIA = AccountId.random();
    static final AccountId STRANGER = AccountId.random();

    /** Stand for the ones of the campaigns, which this module does not know. */
    enum Campaigns implements Reason {
        NOT_FOUND(Kind.NOT_FOUND),
        ONLY_THE_DM(Kind.NOT_ALLOWED);

        private final Kind kind;

        Campaigns(Kind kind) {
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

    final Seats seats = new Seats();
    final Tables tables = new Tables();
    final Maps maps = new Maps();
    final Creatures creatures = new Creatures();
    final Tokens tokens = new Tokens();
    final Combats combats = new Combats();
    final SavedBlows blows = new SavedBlows();
    final Dice dice = new Dice();
    final Drawings drawings = new Drawings();
    final Fogs fogs = new Fogs();
    final Walls walls = new Walls();
    final Hands hands = new Hands();
    final Images images = new Images();
    /** The campaigns where another module has been told that there is a map in front of everybody. */
    final List<CampaignId> mapShown = new ArrayList<>();
    /** What has been told, before deciding who can know it. */
    final List<TableEvent> told = new ArrayList<>();

    final Desk desk = new Desk(seats, tables, maps, fogs, tokens, creatures, CLOCK);
    final Looks looks = new Looks(seats, images);
    final HeldTokens heldTokens = new HeldTokens(hands, told::add);
    final Sheets sheets = new Sheets();
    final Lookout lookout = new Lookout(fogs, walls, tokens, drawings, combats, heldTokens, told::add);
    final Pieces pieces =
            new Pieces(tokens, creatures, combats, hands, heldTokens, lookout, told::add, List.of(sheets));
    final Tray tray = new Tray();
    final Blows hits = new Blows(pieces, creatures, blows);

    /** What has been told about the maps, as it gets to this person. */
    List<TableNews> heardBy(AccountId who) {
        return everythingHeardBy(who).filter(news -> !isAboutACharacter(news)).toList();
    }

    /** What has been told about the characters, wherever they are. */
    List<TableNews> heardOfTheCharactersBy(AccountId who) {
        return everythingHeardBy(who).filter(PlayTable::isAboutACharacter).toList();
    }

    private static boolean isAboutACharacter(TableNews news) {
        return news instanceof CharacterSeen || news instanceof CharacterGone;
    }

    private Stream<TableNews> everythingHeardBy(AccountId who) {
        var viewer = new Viewer(who, who.equals(DM));
        return told.stream().flatMap(event -> event.seenBy(viewer).stream());
    }

    static final class Seats implements CampaignSeats {

        final List<Seat> all =
                new ArrayList<>(List.of(new Seat(DM, true), new Seat(JON, false), new Seat(LUCIA, false)));

        @Override
        public Seat asMember(CampaignId campaign, AccountId account) {
            return all.stream()
                    .filter(seat -> seat.account().equals(account))
                    .findFirst()
                    .orElseThrow(() -> new RefusedException(Campaigns.NOT_FOUND));
        }

        @Override
        public Seat asDm(CampaignId campaign, AccountId account) {
            var seat = asMember(campaign, account);
            if (!seat.dm()) {
                throw new RefusedException(Campaigns.ONLY_THE_DM);
            }
            return seat;
        }

        @Override
        public List<Seat> in(CampaignId campaign) {
            return List.copyOf(all);
        }
    }

    static final class Tables implements GameTableRepositoryPort {

        private final Map<CampaignId, GameTable> saved = new HashMap<>();

        @Override
        public GameTable read(CampaignId campaign) {
            return saved.getOrDefault(campaign, GameTable.empty(campaign));
        }

        @Override
        public GameTable hold(CampaignId campaign) {
            return read(campaign);
        }

        @Override
        public void save(GameTable table) {
            saved.put(table.campaign(), table);
        }

        @Override
        public boolean shows(ImageId image) {
            throw new UnsupportedOperationException("The database answers this one");
        }
    }

    static final class Maps implements BattleMapRepositoryPort {

        private final Map<MapId, BattleMap> saved = new LinkedHashMap<>();

        @Override
        public Optional<BattleMap> find(CampaignId campaign, MapId id) {
            return Optional.ofNullable(saved.get(id))
                    .filter(map -> map.campaign().equals(campaign));
        }

        @Override
        public List<BattleMap> in(CampaignId campaign) {
            return List.copyOf(saved.values());
        }

        @Override
        public void add(BattleMap map) {
            saved.put(map.id(), map);
        }

        @Override
        public BattleMap save(BattleMap map) {
            if (saved.get(map.id()).version() != map.version()) {
                throw new RefusedException(TabletopProblem.MAP_CHANGED);
            }
            var next = new BattleMap(
                    map.id(),
                    map.campaign(),
                    map.name(),
                    map.image(),
                    map.width(),
                    map.height(),
                    map.grid(),
                    map.createdAt(),
                    map.version() + 1);
            saved.put(map.id(), next);
            return next;
        }

        @Override
        public void delete(MapId id) {
            saved.remove(id);
        }
    }

    final class Creatures implements CreatureRepositoryPort {

        private final Map<CreatureId, Creature> saved = new LinkedHashMap<>();

        @Override
        public Optional<Creature> find(CreatureId id) {
            return Optional.ofNullable(saved.get(id));
        }

        @Override
        public List<Creature> charactersIn(CampaignId campaign) {
            return saved.values().stream().filter(Creature::isCharacter).toList();
        }

        @Override
        public List<Creature> of(CampaignId campaign, AccountId owner) {
            return saved.values().stream()
                    .filter(creature -> creature.belongsTo(owner))
                    .toList();
        }

        @Override
        public int count(CampaignId campaign) {
            return saved.size();
        }

        @Override
        public void add(Creature creature) {
            saved.put(creature.id(), creature);
        }

        @Override
        public void save(Creature creature) {
            assertThat(saved.replace(creature.id(), creature)).isNotNull();
        }

        @Override
        public void delete(CreatureId id) {
            saved.remove(id);
            tokens.saved.values().removeIf(token -> token.creature().id().equals(id));
        }

        @Override
        public void deleteAbandoned(CampaignId campaign) {
            saved.values()
                    .removeIf(creature ->
                            !creature.isCharacter() && tokens.of(creature.id()).isEmpty());
        }
    }

    /** As in the database, a token always comes with its creature as it is now, and it knows who sees it. */
    final class Tokens implements TokenRepositoryPort {

        private final Map<TokenId, Token> saved = new LinkedHashMap<>();

        private Stream<Token> all() {
            return saved.values().stream()
                    .map(token -> token.standingFor(
                            creatures.find(token.creature().id()).orElseThrow()))
                    .map(token -> openMap(token.map()).place(token, token.at()));
        }

        @Override
        public Optional<Token> find(TokenId id) {
            return all().filter(token -> token.id().equals(id)).findFirst();
        }

        @Override
        public List<Token> on(MapId map) {
            return all().filter(token -> token.map().equals(map)).toList();
        }

        @Override
        public List<Token> of(CreatureId creature) {
            return all().filter(token -> token.creature().id().equals(creature)).toList();
        }

        @Override
        public int count(MapId map) {
            return on(map).size();
        }

        @Override
        public void add(Token token) {
            saved.put(token.id(), token);
        }

        @Override
        public Token save(Token token) {
            var next = new Token(
                    token.id(),
                    token.map(),
                    token.creature(),
                    token.at(),
                    token.rotation(),
                    token.hidden(),
                    token.version() + 1);
            saved.put(token.id(), next);
            return find(token.id()).orElseThrow();
        }

        @Override
        public List<Token> onTableWith(ImageId image) {
            throw new UnsupportedOperationException("The database answers this one");
        }

        @Override
        public void delete(TokenId id) {
            saved.remove(id);
        }
    }

    final class Combats implements CombatRepositoryPort {

        private final Map<MapId, Combat> saved = new HashMap<>();

        @Override
        public Optional<Combat> on(MapId map) {
            return Optional.ofNullable(saved.get(map))
                    .map(combat -> new Combat(
                            map,
                            combat.fighters().stream()
                                    .map(fighter -> new Fighter(
                                            tokens.find(fighter.token().id()).orElseThrow(), fighter.initiative()))
                                    .toList(),
                            combat.turns()));
        }

        @Override
        public void save(Combat combat) {
            saved.put(combat.map(), combat);
        }

        @Override
        public void delete(MapId map) {
            saved.remove(map);
        }
    }

    static final class SavedBlows implements BlowRepositoryPort {

        final Map<BlowId, Blow> saved = new LinkedHashMap<>();

        @Override
        public Optional<Blow> find(BlowId id) {
            return Optional.ofNullable(saved.get(id));
        }

        @Override
        public void add(Creature creature, Blow blow) {
            assertThat(saved.put(blow.id(), blow)).isNull();
        }

        @Override
        public void undo(BlowId id) {
            saved.computeIfPresent(id, (same, blow) -> blow.undoneNow());
        }
    }

    /** It gives these numbers one after the other. */
    static final class Dice implements QuietDice {

        final Deque<Integer> next = new ArrayDeque<>();

        @Override
        public int roll(int sides) {
            return next.removeFirst();
        }
    }

    /** What the sheets have been told about their characters. */
    static final class Sheets implements FigureChanges {

        record Change(Figure before, Figure after, boolean hurt) {}

        final List<Change> changes = new ArrayList<>();
        final List<String> ready = new ArrayList<>();
        final List<Figure> gone = new ArrayList<>();

        @Override
        public void begins(CampaignId campaign, Figure figure) {
            ready.add(figure.look().name());
        }

        @Override
        public Update changed(CampaignId campaign, AccountId by, Figure before, Figure after, boolean hurt) {
            changes.add(new Change(before, after, hurt));
            var tired = after.exhaustion() > 0;
            return new Update(
                    after.look(),
                    new Numbers(after.points().orElseThrow().most(), 19, tired ? -2 : 0, tired ? "7,5 m" : "9 m", 0));
        }

        @Override
        public void gone(CampaignId campaign, Figure figure) {
            gone.add(figure);
        }
    }

    /** The dice that everybody sees. Each die says the next number of the others. */
    final class Tray implements DiceTray {

        final Map<RollId, Throw> thrown = new LinkedHashMap<>();
        final Map<RollId, Portion> settled = new HashMap<>();

        @Override
        public Thrown roll(CampaignId campaign, AccountId who, Throw what) {
            thrown.put(what.id(), what);
            return new Thrown(what.id(), totalOf(what), Optional.empty(), Optional.empty(), false);
        }

        private int totalOf(Throw what) {
            return what.pieces().stream()
                    .mapToInt(piece -> dice.next.removeFirst() + piece.formula().bonus())
                    .sum();
        }

        @Override
        public Optional<Pending> pending(CampaignId campaign, RollId roll) {
            return Optional.ofNullable(waiting.get(roll)).filter(it -> !settled.containsKey(roll));
        }

        @Override
        public void settle(CampaignId campaign, RollId roll, Portion portion) {
            settled.put(roll, portion);
        }

        /** Damage that somebody has already rolled. */
        final Map<RollId, Pending> waiting = new HashMap<>();
    }

    /** Whether it is on the table does not matter to know who sees a place. */
    private OpenMap openMap(MapId map) {
        return new OpenMap(maps.saved.get(map), true, fogs.on(map));
    }

    static final class Fogs implements FogRepositoryPort {

        private final Map<MapId, Fog> saved = new HashMap<>();

        @Override
        public Optional<Fog> on(MapId map) {
            return Optional.ofNullable(saved.get(map));
        }

        @Override
        public void save(MapId map, Fog fog) {
            saved.put(map, fog);
        }

        @Override
        public void delete(MapId map) {
            saved.remove(map);
        }

        @Override
        public void forget(CampaignId campaign, AccountId player) {
            saved.replaceAll((map, fog) -> fog.closed(Area.all(fog.mesh()), Optional.of(player)));
        }
    }

    static final class Walls implements WallRepositoryPort {

        private final Map<WallId, Wall> saved = new LinkedHashMap<>();

        @Override
        public List<Wall> on(MapId map) {
            return saved.values().stream()
                    .filter(wall -> wall.map().equals(map))
                    .toList();
        }

        @Override
        public void add(List<Wall> walls) {
            walls.forEach(this::save);
        }

        @Override
        public void save(Wall wall) {
            saved.put(wall.id(), wall);
        }

        @Override
        public void delete(List<Wall> walls) {
            walls.forEach(wall -> saved.remove(wall.id()));
        }
    }

    final class Drawings implements DrawingRepositoryPort {

        private final Map<DrawingId, Drawing> saved = new LinkedHashMap<>();

        @Override
        public Optional<Drawing> find(DrawingId id) {
            return Optional.ofNullable(saved.get(id)).map(this::underTheFog);
        }

        @Override
        public List<Drawing> on(MapId map) {
            return saved.values().stream()
                    .filter(drawing -> drawing.map().equals(map))
                    .map(this::underTheFog)
                    .toList();
        }

        private Drawing underTheFog(Drawing drawing) {
            return openMap(drawing.map()).place(drawing);
        }

        @Override
        public int count(MapId map) {
            return saved.size();
        }

        @Override
        public void add(Drawing drawing) {
            saved.put(drawing.id(), drawing);
        }

        @Override
        public void delete(List<Drawing> which) {
            which.forEach(drawing -> saved.remove(drawing.id()));
        }
    }

    static final class Hands implements HandsPort {

        private final Map<TokenId, Held> held = new HashMap<>();

        @Override
        public boolean take(Held token) {
            var before = held.putIfAbsent(token.token().id(), token);
            return before == null || before.hand().equals(token.hand());
        }

        @Override
        public Optional<Held> stillHas(Hand hand, TokenId token) {
            return holding(token).filter(each -> each.hand().equals(hand));
        }

        @Override
        public List<Held> in(CampaignId campaign) {
            return List.copyOf(held.values());
        }

        @Override
        public void update(Held token) {
            held.put(token.token().id(), token);
        }

        @Override
        public Optional<Held> holding(TokenId token) {
            return Optional.ofNullable(held.get(token));
        }

        @Override
        public void letGo(TokenId token) {
            held.remove(token);
        }

        @Override
        public List<Held> letGoOf(String device) {
            var all = held.values().stream()
                    .filter(each -> each.hand().device().equals(device))
                    .toList();
            all.forEach(each -> held.remove(each.token().id()));
            return all;
        }
    }

    static final class Images implements ImageLibrary {

        final List<ImageId> ofTokens = new ArrayList<>();
        final List<ImageId> deleted = new ArrayList<>();

        @Override
        public MapImage keepMap(CampaignId campaign, String name, byte[] image, byte[] small) {
            return new MapImage(ImageId.random(), 2400, 1500);
        }

        @Override
        public ImageId keepPicture(CampaignId campaign, String name, byte[] image, byte[] small) {
            throw new UnsupportedOperationException("The table has no pictures");
        }

        @Override
        public ImageId keepFace(AccountId owner, String name, byte[] image) {
            throw new UnsupportedOperationException("The table only gets the ones of its campaign");
        }

        @Override
        public ImageId keepToken(CampaignId campaign, String name, byte[] image) {
            throw new UnsupportedOperationException("Nobody here has a portrait");
        }

        @Override
        public ImageId faceIn(CampaignId campaign, ImageId face) {
            throw new UnsupportedOperationException("The table only gets the ones of its campaign");
        }

        @Override
        public void checkToken(CampaignId campaign, ImageId image) {
            if (!ofTokens.contains(image)) {
                throw new RefusedException(Campaigns.NOT_FOUND);
            }
        }

        @Override
        public void delete(ImageId image) {
            deleted.add(image);
        }
    }
}
