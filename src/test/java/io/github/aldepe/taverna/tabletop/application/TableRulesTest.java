package io.github.aldepe.taverna.tabletop.application;

import static io.github.aldepe.taverna.tabletop.application.PlayTable.DM;
import static io.github.aldepe.taverna.tabletop.application.PlayTable.JON;
import static io.github.aldepe.taverna.tabletop.application.PlayTable.LUCIA;
import static io.github.aldepe.taverna.tabletop.application.PlayTable.STRANGER;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.DRAWING_NOT_VALID;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.MAP_CHANGED;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.MAP_NOT_FOUND;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.NOT_YOUR_DRAWING;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.NOT_YOUR_TOKEN;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.PLAYERS_CANNOT_DRAW;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.TOKEN_CHANGED;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.TOKEN_IN_ANOTHER_HAND;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.TOKEN_NOT_FOUND;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.TOKEN_NOT_VALID;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.TOKEN_OWNER_NOT_FOUND;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.TOO_MANY_THINGS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.Reason;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.tabletop.application.Draw.NewDrawing;
import io.github.aldepe.taverna.tabletop.application.EditToken.Changes;
import io.github.aldepe.taverna.tabletop.application.HandsPort.Hand;
import io.github.aldepe.taverna.tabletop.application.PlayTable.Campaigns;
import io.github.aldepe.taverna.tabletop.application.PutToken.NewToken;
import io.github.aldepe.taverna.tabletop.domain.Colour;
import io.github.aldepe.taverna.tabletop.domain.DrawingId;
import io.github.aldepe.taverna.tabletop.domain.DrawingKind;
import io.github.aldepe.taverna.tabletop.domain.Grid;
import io.github.aldepe.taverna.tabletop.domain.GridKind;
import io.github.aldepe.taverna.tabletop.domain.Ink;
import io.github.aldepe.taverna.tabletop.domain.MapContents;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.Point;
import io.github.aldepe.taverna.tabletop.domain.TableEvent;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.DrawingAdded;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.DrawingsErased;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.MapChanged;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.PlacePointed;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TableChanged;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TokenChanged;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TokenGone;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TokenHeld;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TokenLetGo;
import io.github.aldepe.taverna.tabletop.domain.Thickness;
import io.github.aldepe.taverna.tabletop.domain.Token;
import io.github.aldepe.taverna.tabletop.domain.TokenId;
import io.github.aldepe.taverna.tabletop.domain.Viewer;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Who can do what on the table, and above all what each one gets to know. */
class TableRulesTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-29T18:00:00Z"), ZoneOffset.UTC);
    private static final Grid GRID = new Grid(GridKind.SQUARE, 100, new Point(0, 0), true, 5);
    private static final Point HERE = new Point(150, 250);
    private static final Point THERE = new Point(950, 850);

    private final PlayTable table = new PlayTable();
    private final CampaignId campaign = CampaignId.random();
    /** The one on the table, and another one that the DM is getting ready. */
    private MapId coast;

    private MapId cave;

    @BeforeEach
    void aMapOnTheTableAndAnotherOneWaiting() {
        coast = addMap(DM);
        cave = addMap(DM);
        show(DM, coast);
        table.told.clear();
    }

    static Stream<Arguments> thingsOfTheDm() {
        return Stream.of(
                thing(
                        "see which maps there are",
                        (test, who) -> new ListMaps(test.table.seats, test.table.maps).execute(test.campaign, who)),
                thing("add a map", TableRulesTest::addMap),
                thing("edit a map", (test, who) -> test.editMap(who, 0)),
                thing(
                        "delete a map",
                        (test, who) -> new DeleteMap(
                                        test.table.seats,
                                        test.table.tables,
                                        test.table.maps,
                                        test.table.hands,
                                        test.table.images,
                                        test.table.told::add,
                                        CLOCK)
                                .execute(test.campaign, test.coast, who)),
                thing("put another map on the table", (test, who) -> test.show(who, test.cave)),
                thing("let the players draw", (test, who) -> test.letPlayersDraw(who, false)),
                thing("put a token", (test, who) -> test.put(who, test.coast, "Trasgo", null, false)),
                thing("edit a token", (test, who) -> test.edit(who, test.tokenOf(JON), null, true)),
                thing("remove a token", (test, who) -> test.remove(who, test.tokenOf(JON))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("thingsOfTheDm")
    void onlyTheDmCan(String name, Action action) {
        refused(() -> action.execute(this, STRANGER), Campaigns.NOT_FOUND);
        refused(() -> action.execute(this, JON), Campaigns.ONLY_THE_DM);
        assertThat(table.told).noneMatch(event -> !(event instanceof TokenChanged));
        action.execute(this, DM);
    }

    @Test
    void aMapThatIsWaitingDoesNotExistForThePlayers() {
        var token = put(DM, cave, "Dragón", JON, false);
        table.told.clear();

        refused(() -> read(JON, cave), MAP_NOT_FOUND);
        refused(() -> take(hand(JON), cave, token), MAP_NOT_FOUND);
        refused(() -> move(hand(JON), cave, token, THERE, 0), MAP_NOT_FOUND);
        refused(() -> draw(JON, cave, false), MAP_NOT_FOUND);
        refused(() -> point(JON, cave), MAP_NOT_FOUND);
        refused(() -> read(JON, new MapId(UUID.randomUUID())), MAP_NOT_FOUND);

        // The DM is getting it ready, and nobody else notices.
        move(hand(DM), cave, token, THERE, 0);
        draw(DM, cave, false);
        point(DM, cave);
        assertThat(heardBy(DM)).hasSize(3);
        assertThat(heardBy(JON)).isEmpty();
    }

    @Test
    void whatIsHiddenDoesNotTravel() {
        put(DM, coast, "Dragón", null, true);
        put(DM, coast, "Sir Aldric", JON, false);
        draw(DM, coast, true);

        assertThat(read(DM, coast).tokens()).extracting(Token::name).containsExactly("Dragón", "Sir Aldric");
        assertThat(read(DM, coast).drawings()).hasSize(1);
        assertThat(read(JON, coast).tokens()).extracting(Token::name).containsExactly("Sir Aldric");
        assertThat(read(JON, coast).drawings()).isEmpty();
    }

    @Test
    void nobodyHearsAboutAHiddenTokenUntilItIsShown() {
        var dragon = put(DM, coast, "Dragón", null, true);
        take(hand(DM), coast, dragon);
        carry(hand(DM), dragon);
        move(hand(DM), coast, dragon, THERE, 0);
        assertThat(heardBy(DM)).hasSize(5);
        assertThat(heardBy(JON)).isEmpty();
        table.told.clear();

        edit(DM, dragon, null, false);
        assertThat(heardBy(JON)).singleElement().isInstanceOfSatisfying(TokenChanged.class, change -> {
            assertThat(change.token().name()).isEqualTo("Dragón");
            assertThat(change.token().at()).isEqualTo(THERE);
        });
        table.told.clear();

        // For the DM it is still there. For the player it has just gone, and what comes next is not told.
        edit(DM, dragon, null, true);
        move(hand(DM), coast, dragon, HERE, 3);
        remove(DM, dragon);
        assertThat(heardBy(DM)).hasExactlyElementsOfTypes(TokenChanged.class, TokenChanged.class, TokenGone.class);
        assertThat(heardBy(JON)).hasExactlyElementsOfTypes(TokenGone.class);
    }

    @Test
    void whoeverPlaysWithAHiddenTokenIsTheOnlyPlayerWhoSeesIt() {
        var rogue = put(DM, coast, "Lía", LUCIA, true);

        move(hand(LUCIA), coast, rogue, THERE, 0);

        assertThat(read(LUCIA, coast).tokens()).hasSize(1);
        assertThat(heardBy(LUCIA)).hasSize(2);
        assertThat(read(JON, coast).tokens()).isEmpty();
        assertThat(heardBy(JON)).isEmpty();
        refused(() -> take(hand(JON), coast, rogue), TOKEN_NOT_FOUND);
    }

    @Test
    void aPlayerOnlyTouchesWhatIsTheirs() {
        var mine = put(DM, coast, "Sir Aldric", JON, false);
        var hers = put(DM, coast, "Lía", LUCIA, false);
        var nobodys = put(DM, coast, "Trasgo", null, false);

        for (var other : List.of(hers, nobodys)) {
            refused(() -> take(hand(JON), coast, other), NOT_YOUR_TOKEN);
            refused(() -> move(hand(JON), coast, other, THERE, 0), NOT_YOUR_TOKEN);
            refused(() -> turn(JON, other, 90, 0), NOT_YOUR_TOKEN);
        }
        move(hand(JON), coast, mine, THERE, 0);
        turn(JON, mine, 90, 1);

        assertThat(table.tokens.find(mine)).get().satisfies(token -> {
            assertThat(token.at()).isEqualTo(THERE);
            assertThat(token.rotation()).isEqualTo(90);
        });
        move(hand(DM), coast, hers, THERE, 0);
    }

    @Test
    void aTokenIsInOneHand() {
        var token = put(DM, coast, "Sir Aldric", JON, false);
        take(hand(JON), coast, token);

        refused(() -> take(hand(DM), coast, token), TOKEN_IN_ANOTHER_HAND);
        refused(() -> move(hand(DM), coast, token, THERE, 0), TOKEN_IN_ANOTHER_HAND);
        // The same person with another device is another hand.
        refused(() -> take(new Hand(JON, "the tablet of Jon"), coast, token), TOKEN_IN_ANOTHER_HAND);

        move(hand(JON), coast, token, THERE, 0);
        take(hand(DM), coast, token);
    }

    @Test
    void whatIsInTheHandIsSeenButNotSaved() {
        var token = put(DM, coast, "Sir Aldric", JON, false);
        table.told.clear();
        take(hand(JON), coast, token);
        carry(hand(JON), token);
        carry(hand(LUCIA), token);

        assertThat(heardBy(LUCIA)).hasExactlyElementsOfTypes(TokenHeld.class, TokenHeld.class);
        assertThat(((TokenHeld) heardBy(LUCIA).getLast()).at()).isEqualTo(THERE);
        assertThat(table.tokens.find(token)).get().extracting(Token::at).isEqualTo(HERE);

        hold().letGo(hand(LUCIA), token);
        assertThat(table.hands.holding(token)).isPresent();
        hold().letGo(hand(JON), token);
        assertThat(table.hands.holding(token)).isEmpty();
        assertThat(heardBy(LUCIA).getLast()).isInstanceOf(TokenLetGo.class);
    }

    @Test
    void whoeverDisappearsLetsGoOfEverything() {
        var first = put(DM, coast, "Trasgo 1", null, false);
        var second = put(DM, coast, "Trasgo 2", null, false);
        take(hand(DM), coast, first);
        take(hand(DM), coast, second);
        table.told.clear();

        hold().letGoOfEverything(hand(DM).device());

        assertThat(heardBy(JON)).hasExactlyElementsOfTypes(TokenLetGo.class, TokenLetGo.class);
        assertThat(table.hands.holding(first)).isEmpty();
    }

    @Test
    void withoutTakingItSomebodyCanBeQuicker() {
        var token = put(DM, coast, "Sir Aldric", JON, false);
        move(hand(DM), coast, token, THERE, 0);

        refused(() -> move(hand(JON), coast, token, HERE, 0), TOKEN_CHANGED);
        refused(() -> turn(JON, token, 90, 0), TOKEN_CHANGED);
        assertThat(table.tokens.find(token)).get().extracting(Token::at).isEqualTo(THERE);

        // But what one has in the hand is put down whatever happened before.
        take(hand(JON), coast, token);
        move(hand(JON), coast, token, HERE, 0);
        assertThat(table.tokens.find(token)).get().extracting(Token::at).isEqualTo(HERE);
    }

    @Test
    void takingATokenAwayAlsoTakesItOutOfTheHand() {
        var token = put(DM, coast, "Sir Aldric", JON, false);
        take(hand(JON), coast, token);

        remove(DM, token);

        assertThat(table.hands.holding(token)).isEmpty();
        refused(() -> move(hand(JON), coast, token, THERE, 0), TOKEN_NOT_FOUND);
    }

    @Test
    void aTokenThatIsHiddenWhileSomebodyCarriesItIsNotSeenGoingBy() {
        var token = put(DM, coast, "Trasgo", null, false);
        take(hand(DM), coast, token);
        edit(DM, token, null, true);
        table.told.clear();

        carry(hand(DM), token);

        assertThat(heardBy(DM)).hasExactlyElementsOfTypes(TokenHeld.class);
        assertThat(heardBy(JON)).isEmpty();
    }

    @Test
    void aTokenSlipsFromTheHandOfWhoeverDoesNotPlayWithItAnyMore() {
        var token = put(DM, coast, "Sir Aldric", JON, false);
        take(hand(JON), coast, token);
        table.told.clear();

        edit(DM, token, LUCIA, false);
        carry(hand(JON), token);

        assertThat(heardBy(LUCIA)).hasExactlyElementsOfTypes(TokenLetGo.class, TokenChanged.class);
        take(hand(LUCIA), coast, token);
    }

    @Test
    void withAnotherMapOnTheTableNobodySeesWhatWasInTheHandsOnTheOneBefore() {
        var knight = put(DM, coast, "Sir Aldric", JON, false);
        var goblin = put(DM, coast, "Trasgo", null, false);
        take(hand(JON), coast, knight);
        take(hand(DM), coast, goblin);
        show(DM, cave);
        table.told.clear();

        carry(hand(JON), knight);
        carry(hand(DM), goblin);

        assertThat(heardBy(JON)).isEmpty();
        assertThat(heardBy(DM)).hasExactlyElementsOfTypes(TokenHeld.class);
        assertThat(table.hands.holding(knight)).isEmpty();
    }

    @Test
    void theDmDecidesWhetherThePlayersDraw() {
        draw(JON, coast, false);
        letPlayersDraw(DM, false);
        refused(() -> draw(JON, coast, false), PLAYERS_CANNOT_DRAW);
        draw(DM, coast, false);
        // Pointing is not drawing.
        point(JON, coast);
        assertThat(heardBy(LUCIA))
                .hasExactlyElementsOfTypes(
                        DrawingAdded.class, TableChanged.class, DrawingAdded.class, PlacePointed.class);

        letPlayersDraw(DM, true);
        draw(JON, coast, false);
    }

    @Test
    void aPlayerCannotDrawInSecret() {
        draw(JON, coast, true);

        assertThat(read(LUCIA, coast).drawings()).hasSize(1);
    }

    @Test
    void eachOneErasesWhatIsTheirsAndTheDmAnything() {
        var ofJon = draw(JON, coast, false);
        var ofLucia = draw(LUCIA, coast, false);
        var secret = draw(DM, coast, true);
        table.told.clear();

        refused(() -> erase().execute(campaign, coast, JON, ofLucia), NOT_YOUR_DRAWING);
        // Saying that it is not theirs would already say that it is there.
        erase().execute(campaign, coast, JON, secret);
        assertThat(table.told).isEmpty();
        letPlayersDraw(DM, false);
        erase().execute(campaign, coast, JON, ofJon);
        erase().execute(campaign, coast, JON, ofJon);
        assertThat(table.told).hasExactlyElementsOfTypes(TableChanged.class, DrawingsErased.class);

        erase().execute(campaign, coast, DM, ofLucia);
        assertThat(read(DM, coast).drawings()).hasSize(1);
    }

    @Test
    void erasingEverythingOnlyReachesWhatOneCanErase() {
        draw(JON, coast, false);
        draw(LUCIA, coast, false);
        draw(DM, coast, true);
        table.told.clear();

        erase().everything(campaign, coast, JON);
        assertThat(read(DM, coast).drawings()).hasSize(2);

        erase().everything(campaign, coast, DM);
        assertThat(read(DM, coast).drawings()).isEmpty();
        // The players are not told that there was a third one.
        assertThat(((DrawingsErased) heardBy(LUCIA).getLast()).drawings()).hasSize(1);
        assertThat(((DrawingsErased) heardBy(DM).getLast()).drawings()).hasSize(2);
    }

    @Test
    void askingTwiceForTheSameDoesItOnce() {
        var token = newToken("Trasgo", null, false);
        put().execute(campaign, coast, DM, token);
        put().execute(campaign, coast, DM, token);
        var line = newDrawing(false);
        draw().execute(campaign, coast, JON, line);
        draw().execute(campaign, coast, JON, line);

        assertThat(table.told).hasExactlyElementsOfTypes(TokenChanged.class, DrawingAdded.class);
        // Nobody can use it to find out what others have.
        refused(() -> draw().execute(campaign, coast, LUCIA, line), DRAWING_NOT_VALID);
        refused(() -> put().execute(campaign, cave, DM, token), TOKEN_NOT_VALID);
    }

    @Test
    void theOwnerAndTheImageAreOfTheCampaign() {
        refused(() -> put(DM, coast, "Sir Aldric", STRANGER, false), TOKEN_OWNER_NOT_FOUND);
        var token = put(DM, coast, "Sir Aldric", null, false);
        refused(() -> edit(DM, token, STRANGER, false), TOKEN_OWNER_NOT_FOUND);

        var image = ImageId.random();
        var withImage = new NewToken(
                new TokenId(UUID.randomUUID()), "Trasgo", Optional.of(image), HERE, 1, 0, Optional.empty(), false);
        refused(() -> put().execute(campaign, coast, DM, withImage), Campaigns.NOT_FOUND);
        table.images.ofTokens.add(image);
        put().execute(campaign, coast, DM, withImage);
    }

    @Test
    void aMapHasRoomForSoManyTokens() {
        for (var i = 0; i < PutToken.MAX_TOKENS; i++) {
            put(DM, coast, "Rata", null, false);
        }
        refused(() -> put(DM, coast, "Rata", null, false), TOO_MANY_THINGS);
    }

    @Test
    void theTokensOfWhoeverLeavesStayWithoutAnOwner() {
        var token = put(DM, coast, "Sir Aldric", JON, false);
        put(DM, cave, "Otro", JON, false);
        take(hand(JON), coast, token);
        table.told.clear();

        new LeaveTokensBehind(table.tables, table.maps, table.tokens, table.hands, table.told::add, CLOCK)
                .left(campaign, JON);

        assertThat(table.tokens.find(token))
                .get()
                .satisfies(it -> assertThat(it.owner()).isEmpty());
        assertThat(table.tokens.of(campaign, JON)).isEmpty();
        // And whatever they were carrying is not in their hand any more.
        assertThat(heardBy(LUCIA)).hasExactlyElementsOfTypes(TokenLetGo.class, TokenChanged.class);
        assertThat(heardBy(DM)).hasSize(3);
        assertThat(table.hands.holding(token)).isEmpty();
    }

    @Test
    void eachChangeHasABiggerStampAndWhatIsRefusedHasNone() {
        var token = put(DM, coast, "Sir Aldric", JON, false);
        refused(() -> move(hand(LUCIA), coast, token, THERE, 0), NOT_YOUR_TOKEN);
        move(hand(JON), coast, token, THERE, 0);
        draw(JON, coast, false);

        var stamps = table.told.stream()
                .map(event -> switch (event) {
                    case TokenChanged change -> change.stamp();
                    case DrawingAdded added -> added.stamp();
                    default -> throw new AssertionError(event);
                })
                .toList();
        assertThat(stamps).hasSize(3).isSorted().doesNotHaveDuplicates();
        assertThat(read(JON, coast).stamp()).isEqualTo(stamps.getLast());
    }

    @Test
    void puttingTheSameMapAgainChangesNothing() {
        show(DM, coast);
        assertThat(table.told).isEmpty();

        show(DM, cave);
        assertThat(heardBy(JON))
                .singleElement()
                .isInstanceOfSatisfying(
                        TableChanged.class,
                        change -> assertThat(change.table().map()).contains(cave));
        refused(() -> read(JON, coast), MAP_NOT_FOUND);
    }

    @Test
    void deletingTheMapThatIsOnTheTableClearsTheTable() {
        var image = table.maps.find(campaign, coast).orElseThrow().image();

        new DeleteMap(table.seats, table.tables, table.maps, table.hands, table.images, table.told::add, CLOCK)
                .execute(campaign, coast, DM);

        assertThat(heardBy(JON))
                .singleElement()
                .isInstanceOfSatisfying(
                        TableChanged.class,
                        change -> assertThat(change.table().map()).isEmpty());
        assertThat(table.images.deleted).containsExactly(image);
    }

    @Test
    void twoPeopleWhoEditAMapAtOnceDoNotUndoEachOther() {
        editMap(DM, 0);
        assertThat(heardBy(JON)).singleElement().isInstanceOf(MapChanged.class);
        refused(() -> editMap(DM, 0), MAP_CHANGED);
        editMap(DM, 1);
    }

    private MapId addMap(AccountId who) {
        return new AddMap(table.seats, table.maps, table.images, CLOCK)
                .execute(campaign, who, "La costa", GRID, new byte[0], new byte[0])
                .id();
    }

    private void editMap(AccountId who, int version) {
        new EditMap(table.seats, table.tables, table.maps, table.told::add, CLOCK)
                .execute(campaign, coast, who, "El faro", GRID, version);
    }

    private void show(AccountId who, MapId map) {
        new ShowMap(table.seats, table.tables, table.maps, table.hands, table.told::add, CLOCK)
                .execute(campaign, who, Optional.of(map));
    }

    private void letPlayersDraw(AccountId who, boolean allowed) {
        new LetPlayersDraw(table.seats, table.tables, table.maps, table.told::add, CLOCK)
                .execute(campaign, who, allowed);
    }

    private MapContents read(AccountId who, MapId map) {
        return new ReadMap(table.seats, table.tables, table.maps, table.tokens, table.drawings, CLOCK)
                .execute(campaign, map, who);
    }

    private PutToken put() {
        return new PutToken(table.seats, table.tables, table.maps, table.tokens, table.images, table.told::add, CLOCK);
    }

    private static NewToken newToken(String name, AccountId owner, boolean hidden) {
        return new NewToken(
                new TokenId(UUID.randomUUID()), name, Optional.empty(), HERE, 1, 0, Optional.ofNullable(owner), hidden);
    }

    private TokenId put(AccountId who, MapId map, String name, AccountId owner, boolean hidden) {
        var token = newToken(name, owner, hidden);
        put().execute(campaign, map, who, token);
        return token.id();
    }

    private TokenId tokenOf(AccountId owner) {
        return put(DM, coast, "Sir Aldric", owner, false);
    }

    private void edit(AccountId who, TokenId id, AccountId owner, boolean hidden) {
        var token = table.tokens.find(id).orElseThrow();
        new EditToken(
                        table.seats,
                        table.tables,
                        table.maps,
                        table.tokens,
                        table.hands,
                        table.images,
                        table.told::add,
                        CLOCK)
                .execute(
                        campaign,
                        token.map(),
                        who,
                        new Changes(
                                id,
                                token.name(),
                                token.image(),
                                token.size(),
                                Optional.ofNullable(owner),
                                hidden,
                                token.version()));
    }

    private void turn(AccountId who, TokenId token, int degrees, int version) {
        new TurnToken(table.seats, table.tables, table.maps, table.tokens, table.told::add, CLOCK)
                .execute(campaign, coast, who, token, degrees, version);
    }

    private void remove(AccountId who, TokenId token) {
        new RemoveToken(table.seats, table.tables, table.maps, table.tokens, table.hands, table.told::add, CLOCK)
                .execute(campaign, coast, who, token);
    }

    private static Hand hand(AccountId account) {
        return new Hand(account, "the laptop of " + account);
    }

    private HoldToken hold() {
        return new HoldToken(table.seats, table.tables, table.maps, table.tokens, table.hands, table.told::add, CLOCK);
    }

    private void take(Hand who, MapId map, TokenId token) {
        hold().take(campaign, map, who, token);
    }

    private void carry(Hand who, TokenId token) {
        hold().carry(who, token, THERE);
    }

    private void move(Hand who, MapId map, TokenId token, Point to, int version) {
        new MoveToken(table.seats, table.tables, table.maps, table.tokens, table.hands, table.told::add, CLOCK)
                .execute(campaign, map, who, token, to, version);
    }

    private Draw draw() {
        return new Draw(table.seats, table.tables, table.maps, table.drawings, table.told::add, CLOCK);
    }

    private static NewDrawing newDrawing(boolean hidden) {
        return new NewDrawing(
                new DrawingId(UUID.randomUUID()),
                DrawingKind.LINE,
                List.of(HERE, THERE),
                "",
                new Ink(Colour.RED, Thickness.MEDIUM, false),
                hidden);
    }

    private DrawingId draw(AccountId who, MapId map, boolean hidden) {
        var line = newDrawing(hidden);
        draw().execute(campaign, map, who, line);
        return line.id();
    }

    private Erase erase() {
        return new Erase(table.seats, table.tables, table.maps, table.drawings, table.told::add, CLOCK);
    }

    private void point(AccountId who, MapId map) {
        new PointAt(table.seats, table.tables, table.maps, table.told::add, CLOCK).execute(campaign, map, who, THERE);
    }

    /** What has been told, as it gets to this person. */
    private List<TableEvent> heardBy(AccountId who) {
        var viewer = new Viewer(who, who.equals(DM));
        return table.told.stream()
                .flatMap(event -> event.seenBy(viewer).stream())
                .map(TableEvent.class::cast)
                .toList();
    }

    private static void refused(ThrowingCallable action, Reason reason) {
        assertThatExceptionOfType(RefusedException.class).isThrownBy(action).returns(reason, RefusedException::reason);
    }

    interface Action {
        void execute(TableRulesTest test, AccountId who);
    }

    private static Arguments thing(String name, Action action) {
        return Arguments.of(name, action);
    }
}
