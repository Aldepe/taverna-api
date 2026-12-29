package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.campaigns.Seat;
import io.github.aldepe.taverna.images.ImageLibrary;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.Reason;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.tabletop.domain.BattleMap;
import io.github.aldepe.taverna.tabletop.domain.Drawing;
import io.github.aldepe.taverna.tabletop.domain.DrawingId;
import io.github.aldepe.taverna.tabletop.domain.GameTable;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.TableEvent;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import io.github.aldepe.taverna.tabletop.domain.Token;
import io.github.aldepe.taverna.tabletop.domain.TokenId;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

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
    final Tokens tokens = new Tokens();
    final Drawings drawings = new Drawings();
    final Hands hands = new Hands();
    final Images images = new Images();
    /** What has been told, before deciding who can know it. */
    final List<TableEvent> told = new ArrayList<>();

    final Desk desk = new Desk(seats, tables, maps, CLOCK);
    final TokenLooks looks = new TokenLooks(seats, images);
    final HeldTokens heldTokens = new HeldTokens(hands, told::add);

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
        public boolean shows(ImageId image, AccountId player) {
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

    static final class Tokens implements TokenRepositoryPort {

        private final Map<TokenId, Token> saved = new LinkedHashMap<>();

        @Override
        public Optional<Token> find(TokenId id) {
            return Optional.ofNullable(saved.get(id));
        }

        @Override
        public List<Token> on(MapId map) {
            return saved.values().stream()
                    .filter(token -> token.map().equals(map))
                    .toList();
        }

        @Override
        public List<Token> of(CampaignId campaign, AccountId owner) {
            return saved.values().stream()
                    .filter(token -> token.owner().filter(owner::equals).isPresent())
                    .toList();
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
                    token.name(),
                    token.image(),
                    token.at(),
                    token.size(),
                    token.rotation(),
                    token.owner(),
                    token.hidden(),
                    token.version() + 1);
            saved.put(token.id(), next);
            return next;
        }

        @Override
        public void delete(TokenId id) {
            saved.remove(id);
        }
    }

    static final class Drawings implements DrawingRepositoryPort {

        private final Map<DrawingId, Drawing> saved = new LinkedHashMap<>();

        @Override
        public Optional<Drawing> find(DrawingId id) {
            return Optional.ofNullable(saved.get(id));
        }

        @Override
        public List<Drawing> on(MapId map) {
            return List.copyOf(saved.values());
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
