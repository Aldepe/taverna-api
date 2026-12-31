package io.github.aldepe.taverna.tabletop.application;

import static io.github.aldepe.taverna.tabletop.application.PlayTable.CLOCK;
import static io.github.aldepe.taverna.tabletop.application.PlayTable.DM;
import static io.github.aldepe.taverna.tabletop.application.PlayTable.JON;
import static io.github.aldepe.taverna.tabletop.application.PlayTable.LUCIA;
import static io.github.aldepe.taverna.tabletop.application.PlayTable.STRANGER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import io.github.aldepe.taverna.images.ImagePieces;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.Area;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.Mesh;
import io.github.aldepe.taverna.shared.Reason;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.tabletop.application.BuildWalls.NewWall;
import io.github.aldepe.taverna.tabletop.application.Draw.NewDrawing;
import io.github.aldepe.taverna.tabletop.application.HandsPort.Hand;
import io.github.aldepe.taverna.tabletop.domain.BattleMap;
import io.github.aldepe.taverna.tabletop.domain.Colour;
import io.github.aldepe.taverna.tabletop.domain.Creature;
import io.github.aldepe.taverna.tabletop.domain.Creatures;
import io.github.aldepe.taverna.tabletop.domain.DrawingId;
import io.github.aldepe.taverna.tabletop.domain.DrawingKind;
import io.github.aldepe.taverna.tabletop.domain.Grid;
import io.github.aldepe.taverna.tabletop.domain.GridKind;
import io.github.aldepe.taverna.tabletop.domain.Ink;
import io.github.aldepe.taverna.tabletop.domain.Light;
import io.github.aldepe.taverna.tabletop.domain.Point;
import io.github.aldepe.taverna.tabletop.domain.SeenMap;
import io.github.aldepe.taverna.tabletop.domain.SeenToken;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.DrawingAdded;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.DrawingsErased;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TokenGone;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TokenHeld;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.WallsBuilt;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.WallsGone;
import io.github.aldepe.taverna.tabletop.domain.TableNews.CombatSeen;
import io.github.aldepe.taverna.tabletop.domain.TableNews.FogSeen;
import io.github.aldepe.taverna.tabletop.domain.TableNews.TokenSeen;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import io.github.aldepe.taverna.tabletop.domain.Thickness;
import io.github.aldepe.taverna.tabletop.domain.Token;
import io.github.aldepe.taverna.tabletop.domain.Wall;
import io.github.aldepe.taverna.tabletop.domain.WallId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * A map of 1200 by 600 pixels, with squares of 100. A wall in the middle cuts it in two rooms, with a door at half of its
 * height. Sir Aldric is in the first one, and a goblin waits in the other.
 */
class FogRulesTest {

    private static final Point IN_THE_FIRST = new Point(250, 350);
    private static final Point IN_THE_SECOND = new Point(950, 350);

    private final PlayTable table = new PlayTable();
    private final Cutter cutter = new Cutter();
    private final CampaignId campaign = CampaignId.random();
    private final MapId cave = new MapId(UUID.randomUUID());
    private final WallId door = new WallId(UUID.randomUUID());
    private final CoverMap cover =
            new CoverMap(table.desk, table.fogs, table.lookout, table.pieces, table.tokens, cutter);
    private final OpenPlaces places = new OpenPlaces(table.desk, table.seats, table.fogs, table.lookout);
    private final BuildWalls walls = new BuildWalls(table.desk, table.walls, table.lookout, table.told::add);
    private final MoveToken move = new MoveToken(table.desk, table.pieces, table.walls, table.hands, table.told::add);

    private TokenId aldric;
    private TokenId goblin;

    /** The images are a matter of another module. */
    private static final class Cutter implements ImagePieces {

        boolean done = true;
        Area asked;

        @Override
        public boolean areThere(ImageId image) {
            return done;
        }

        @Override
        public void keep(ImageId image, List<byte[]> pieces) {
            done = true;
        }

        @Override
        public byte[] piece(ImageId image, int column, int row, Area seen) {
            asked = seen;
            return new byte[] {1};
        }
    }

    @BeforeEach
    void theMapIsOnTheTable() {
        table.maps.add(new BattleMap(
                cave,
                campaign,
                "La cueva",
                ImageId.random(),
                1200,
                600,
                new Grid(GridKind.SQUARE, 100, new Point(0, 0), true, 1.5),
                CLOCK.instant(),
                0));
        new ShowMap(table.desk, table.heldTokens, table.told::add, List.of()).execute(campaign, DM, Optional.of(cave));
        aldric = put(Creatures.character(campaign, "Sir Aldric", JON, 44, 1), IN_THE_FIRST);
        goblin = put(Creatures.monster(campaign, "Trasgo", 7, 2), IN_THE_SECOND);
        table.told.clear();
    }

    // By hand

    @Test
    void atTheBeginningItCoversEverythingButTheCompanions() {
        cover.cover(campaign, cave, DM, false, false);

        assertThat(namesSeenBy(JON)).containsExactly("Sir Aldric");
        assertThat(namesSeenBy(LUCIA)).as("they are a group").containsExactly("Sir Aldric");
        assertThat(namesSeenBy(DM)).containsExactly("Sir Aldric", "Trasgo");
        assertThat(told(LUCIA, TokenGone.class))
                .singleElement()
                .satisfies(gone -> assertThat(gone.token().id()).isEqualTo(goblin));
        assertThat(told(LUCIA, FogSeen.class)).singleElement().satisfies(seen -> {
            assertThat(seen.fog().orElseThrow().clear().isEmpty()).isTrue();
            assertThat(seen.fog().orElseThrow().backstage())
                    .as("only for the DM")
                    .isEmpty();
        });
        assertThat(told(DM, TokenGone.class)).isEmpty();
        assertThat(told(DM, FogSeen.class).getFirst().fog().orElseThrow().backstage())
                .isPresent();
    }

    @Test
    void whatTheDmUncoversAppearsAndWhatIsCoveredAgainGoes() {
        cover.cover(campaign, cave, DM, false, false);
        table.told.clear();

        places.open(campaign, cave, DM, box(900, 300, 1000, 400), Optional.empty());

        assertThat(namesSeenBy(JON)).containsExactly("Sir Aldric", "Trasgo");
        assertThat(told(JON, TokenSeen.class))
                .singleElement()
                .satisfies(seen -> assertThat(seen.token().id()).isEqualTo(goblin));
        table.told.clear();

        places.close(campaign, cave, DM, box(850, 250, 960, 380), Optional.empty());

        assertThat(namesSeenBy(JON)).containsExactly("Sir Aldric");
        assertThat(told(JON, TokenGone.class)).hasSize(1);
        assertThat(told(JON, TokenSeen.class)).isEmpty();
        assertThat(seenBy(JON).fog().orElseThrow().clear().has(990, 390))
                .as("the rest is still open")
                .isTrue();
    }

    @Test
    void aPlaceCanBeOpenOnlyForOneOfThem() {
        cover.cover(campaign, cave, DM, false, false);
        table.told.clear();

        places.open(campaign, cave, DM, box(900, 300, 1000, 400), Optional.of(LUCIA));

        assertThat(namesSeenBy(LUCIA)).contains("Trasgo");
        assertThat(namesSeenBy(JON)).doesNotContain("Trasgo");
        assertThat(table.heardBy(JON))
                .as("he does not even know that something has happened")
                .isEmpty();
        assertThat(told(DM, FogSeen.class)).hasSize(1);
        table.told.clear();

        places.close(campaign, cave, DM, box(0, 0, 1200, 600), Optional.empty());

        assertThat(namesSeenBy(LUCIA)).as("for everybody is also for her").doesNotContain("Trasgo");
    }

    @Test
    void theOneWhoIsCarriedOverTheFogIsNotSeenGoingBy() {
        cover.cover(campaign, cave, DM, false, false);
        places.open(campaign, cave, DM, box(900, 300, 1000, 400), Optional.empty());
        var hold = new HoldToken(table.desk, table.hands, table.told::add);
        var hand = new Hand(DM, "pc");
        hold.take(campaign, cave, hand, goblin);
        table.told.clear();

        hold.carry(hand, goblin, new Point(910, 310));
        hold.carry(hand, goblin, new Point(700, 310));

        assertThat(told(JON, TokenHeld.class)).extracting(held -> held.at().x()).containsExactly(910.0);
        assertThat(told(DM, TokenHeld.class)).hasSize(2);
        table.told.clear();

        places.close(campaign, cave, DM, box(0, 0, 1200, 600), Optional.empty());
        hold.carry(hand, goblin, new Point(910, 310));

        assertThat(told(JON, TokenHeld.class))
                .as("the hand knows that it is covered now")
                .isEmpty();
    }

    @Test
    void walkingIntoTheFogIsDisappearing() {
        cover.cover(campaign, cave, DM, false, false);
        places.open(campaign, cave, DM, box(900, 300, 1000, 400), Optional.empty());
        table.told.clear();

        moveTo(DM, goblin, new Point(650, 350));

        assertThat(told(JON, TokenSeen.class)).isEmpty();
        assertThat(told(JON, TokenGone.class)).hasSize(1);
        assertThat(told(DM, TokenSeen.class)).hasSize(1);
        table.told.clear();

        moveTo(DM, goblin, new Point(650, 450));
        assertThat(table.heardBy(JON)).as("what happens in there is not told").isEmpty();
        moveTo(DM, goblin, new Point(950, 350));
        assertThat(told(JON, TokenSeen.class)).hasSize(1);
    }

    @Test
    void theFogAlsoCoversWhatTheDmDrawsButNotWhatThePlayersDo() {
        cover.cover(campaign, cave, DM, false, false);
        places.open(campaign, cave, DM, box(100, 100, 400, 400), Optional.empty());
        table.told.clear();

        var trap = draw(DM, new Point(150, 150), new Point(600, 150));
        var plan = draw(JON, new Point(150, 250), new Point(1000, 250));

        assertThat(told(LUCIA, DrawingAdded.class))
                .extracting(added -> added.drawing().id())
                .containsExactly(plan);
        assertThat(seenBy(LUCIA).drawings()).extracting(it -> it.id()).containsExactly(plan);
        table.told.clear();

        places.open(campaign, cave, DM, box(400, 100, 700, 200), Optional.empty());

        assertThat(told(LUCIA, DrawingAdded.class))
                .extracting(added -> added.drawing().id())
                .containsExactly(trap);
        table.told.clear();

        places.close(campaign, cave, DM, box(580, 100, 620, 200), Optional.empty());

        assertThat(told(LUCIA, DrawingsErased.class)).hasSize(1);
        assertThat(told(DM, DrawingsErased.class)).isEmpty();
    }

    @Test
    void inACombatTheOnesInTheFogAreASecret() {
        table.dice.next.addAll(List.of(18));
        new RunCombat(table.desk, table.pieces, table.combats, table.dice)
                .join(campaign, cave, DM, List.of(goblin, aldric));
        new WriteInitiative(table.desk, table.pieces, table.tray).write(campaign, cave, DM, aldric, 12);
        table.told.clear();

        cover.cover(campaign, cave, DM, false, false);

        assertThat(fightersSeenBy(JON)).containsExactly(aldric);
        assertThat(told(JON, CombatSeen.class)).hasSize(1);
        var pass = new PassTurn(table.desk, table.pieces, table.dice);
        pass.execute(campaign, cave, DM, Optional.empty(), 0);
        assertThat(seenBy(JON).combat().orElseThrow().playing())
                .as("somebody plays in secret")
                .isEmpty();
        assertThat(seenBy(DM).combat().orElseThrow().playing()).contains(goblin);

        places.open(campaign, cave, DM, box(900, 300, 1000, 400), Optional.empty());

        assertThat(fightersSeenBy(JON)).containsExactly(goblin, aldric);
        assertThat(seenBy(JON).combat().orElseThrow().playing()).contains(goblin);
    }

    @Test
    void withoutTheFogEverythingIsBack() {
        cover.cover(campaign, cave, DM, false, false);
        table.told.clear();

        cover.takeAway(campaign, cave, DM);

        assertThat(namesSeenBy(JON)).containsExactly("Sir Aldric", "Trasgo");
        assertThat(told(JON, FogSeen.class))
                .singleElement()
                .satisfies(seen -> assertThat(seen.fog()).isEmpty());
        assertThat(told(JON, TokenSeen.class)).hasSize(1);
        table.told.clear();
        cover.takeAway(campaign, cave, DM);
        assertThat(table.told).as("there was nothing left").isEmpty();
    }

    // With eyes

    @Test
    void theCharactersSeeUpToTheWalls() {
        build();
        cover.cover(campaign, cave, DM, true, false);

        assertThat(sees(JON, 300, 100)).isTrue();
        assertThat(sees(JON, 950, 350)).isFalse();
        assertThat(namesSeenBy(JON)).doesNotContain("Trasgo");
        table.told.clear();

        walls.open(campaign, cave, DM, door, true);

        assertThat(sees(LUCIA, 950, 350)).as("what one sees, all of them do").isTrue();
        assertThat(namesSeenBy(LUCIA)).contains("Trasgo");
        assertThat(told(JON, WallsBuilt.class))
                .as("the walls are only for the DM")
                .isEmpty();
        assertThat(told(DM, WallsBuilt.class)).hasSize(1);
        assertThat(seenBy(JON).walls()).isEmpty();
        assertThat(seenBy(DM).walls()).hasSize(3);
    }

    @Test
    void whatTheyHaveAlreadySeenIsRememberedWithoutWhoeverIsThere() {
        build();
        walls.open(campaign, cave, DM, door, true);
        cover.cover(campaign, cave, DM, true, false);
        assertThat(namesSeenBy(JON)).contains("Trasgo");
        table.told.clear();

        walls.open(campaign, cave, DM, door, false);

        var fog = seenBy(JON).fog().orElseThrow();
        assertThat(fog.clear().has(950, 350)).isFalse();
        assertThat(fog.dim().has(950, 350)).as("they still know the room").isTrue();
        assertThat(namesSeenBy(JON)).as("but not who is there now").doesNotContain("Trasgo");
        assertThat(told(JON, TokenGone.class)).hasSize(1);
    }

    @Test
    void aPlayerOnlyGoesWhereThereIsAWay() {
        build();
        cover.cover(campaign, cave, DM, true, false);

        moveTo(JON, aldric, new Point(450, 150));
        refused(() -> moveTo(JON, aldric, IN_THE_SECOND), TabletopProblem.NO_WAY_THERE);
        assertThat(sees(JON, 950, 150)).isFalse();

        walls.open(campaign, cave, DM, door, true);
        moveTo(JON, aldric, new Point(550, 350));
        moveTo(JON, aldric, new Point(850, 350));
        assertThat(sees(JON, 1150, 50)).as("the whole second room").isTrue();
        assertThat(seenBy(JON).fog().orElseThrow().dim().has(50, 550))
                .as("the first one is only remembered")
                .isTrue();
    }

    @Test
    void theDmTakesAnybodyAnywhere() {
        build();
        cover.cover(campaign, cave, DM, true, false);

        moveTo(DM, aldric, new Point(850, 150));

        assertThat(sees(JON, 950, 350)).isTrue();
        assertThat(sees(JON, 300, 100)).isFalse();
    }

    @Test
    void withoutEyesAPlayerGoesWhereverTheyWant() {
        build();
        cover.cover(campaign, cave, DM, false, false);

        moveTo(JON, aldric, IN_THE_SECOND);

        assertThat(sees(JON, 950, 350)).as("going there does not open anything").isFalse();
    }

    @Test
    void inTheDarkEachOneSeesWhatTheirEyesOrTheirLightAllow() {
        cover.cover(campaign, cave, DM, true, true);

        assertThat(sees(JON, 340, 350)).as("what they can touch").isTrue();
        assertThat(sees(JON, 450, 350)).isFalse();
        table.told.clear();

        new CarryLight(table.desk, table.pieces).execute(campaign, cave, JON, aldric, Optional.of(Light.CANDLE));

        assertThat(sees(LUCIA, 440, 350)).as("three metres are two squares").isTrue();
        assertThat(sees(LUCIA, 470, 350)).isFalse();
        assertThat(told(LUCIA, TokenSeen.class))
                .singleElement()
                .satisfies(seen -> assertThat(seen.token().creature().light()).contains(Light.CANDLE));
        assertThat(told(LUCIA, FogSeen.class)).hasSize(1);
        refused(
                () -> new CarryLight(table.desk, table.pieces)
                        .execute(campaign, cave, LUCIA, aldric, Optional.of(Light.TORCH)),
                TabletopProblem.NOT_YOUR_TOKEN);
    }

    @Test
    void onTheirWayTheySeeWhatThereIsAtBothSides() {
        // A wall along the corridor, with a gap that only is in front of whoever goes by.
        walls.build(
                campaign,
                cave,
                DM,
                List.of(
                        wall(0, 300, 550, 300, Wall.Kind.WALL, new WallId(UUID.randomUUID())),
                        wall(650, 300, 1200, 300, Wall.Kind.WALL, new WallId(UUID.randomUUID()))));
        cover.cover(campaign, cave, DM, true, false);
        assertThat(knows(JON, 600, 20))
                .as("from here the gap is too much to a side")
                .isFalse();

        moveTo(JON, aldric, new Point(1150, 350));

        assertThat(knows(JON, 600, 20)).as("they went by it").isTrue();
        assertThat(sees(JON, 600, 20)).isFalse();
    }

    @Test
    void whatIsOpenByHandIsAlwaysInSight() {
        build();
        cover.cover(campaign, cave, DM, true, false);

        places.open(campaign, cave, DM, box(900, 300, 1000, 400), Optional.empty());
        assertThat(namesSeenBy(JON)).contains("Trasgo");

        cover.cover(campaign, cave, DM, false, false);
        assertThat(sees(JON, 300, 100))
                .as("what they had discovered stays open")
                .isTrue();
        assertThat(sees(JON, 650, 550)).isFalse();
    }

    @Test
    void theEyesGoWithTheCharacter() {
        build();
        cover.cover(campaign, cave, DM, true, false);
        var token = table.tokens.find(aldric).orElseThrow();
        table.told.clear();

        new RemoveToken(table.desk, table.pieces).execute(campaign, cave, DM, aldric);

        assertThat(sees(LUCIA, 300, 100)).isFalse();
        assertThat(knows(LUCIA, 300, 100)).isTrue();

        put(token.creature(), new Point(850, 150));
        assertThat(sees(LUCIA, 950, 350)).isTrue();
    }

    @Test
    void demolishingAWallLetsThemSee() {
        build();
        cover.cover(campaign, cave, DM, true, false);
        table.told.clear();

        walls.demolish(campaign, cave, DM, Set.of(door, new WallId(UUID.randomUUID())));
        walls.demolish(campaign, cave, DM, Set.of(door));

        assertThat(sees(JON, 950, 350)).isTrue();
        assertThat(told(DM, WallsGone.class))
                .singleElement()
                .satisfies(gone -> assertThat(gone.walls()).containsExactly(door));
        assertThat(told(JON, WallsGone.class)).isEmpty();
    }

    // The image

    @Test
    void aPlayerGetsThePiecesWithWhatTheyKnow() {
        var read = new ReadPiece(table.desk, cutter);
        refused(() -> read.execute(campaign, cave, JON, 0, 0), TabletopProblem.NOTHING_TO_SEE);
        cover.cover(campaign, cave, DM, false, false);
        refused(() -> read.execute(campaign, cave, JON, 0, 0), TabletopProblem.NOTHING_TO_SEE);

        places.open(campaign, cave, DM, box(900, 300, 1000, 400), Optional.of(LUCIA));

        refused(() -> read.execute(campaign, cave, JON, 1, 0), TabletopProblem.NOTHING_TO_SEE);
        var hers = read.execute(campaign, cave, LUCIA, 1, 0);
        assertThat(cutter.asked.has(950, 350)).isTrue();
        assertThat(cutter.asked.has(850, 350)).isFalse();
        places.open(campaign, cave, DM, box(600, 300, 1000, 400), Optional.empty());
        var bigger = read.execute(campaign, cave, LUCIA, 1, 0);
        assertThat(bigger.print()).isNotEqualTo(hers.print());
        assertThat(read.execute(campaign, cave, JON, 1, 0).print()).isEqualTo(bigger.print());
        refused(() -> read.execute(campaign, cave, LUCIA, 9, 0), TabletopProblem.NOTHING_TO_SEE);
        refused(() -> read.execute(campaign, cave, LUCIA, -1, 0), TabletopProblem.NOTHING_TO_SEE);
    }

    @Test
    void theImageHasToBeInPiecesBefore() {
        cutter.done = false;
        refused(() -> cover.cover(campaign, cave, DM, false, false), TabletopProblem.NOT_IN_PIECES);

        cover.cut(campaign, cave, DM, List.of());
        cover.cover(campaign, cave, DM, false, false);

        assertThat(table.fogs.on(cave)).isPresent();
    }

    // Who can do it

    @Test
    void onlyTheDmDecidesWhatIsSeen() {
        build();
        cover.cover(campaign, cave, DM, true, false);
        var before = table.fogs.on(cave);
        List<ThrowingCallable> attempts = new ArrayList<>();
        for (var who : List.of(JON, STRANGER)) {
            attempts.add(() -> cover.cover(campaign, cave, who, false, false));
            attempts.add(() -> cover.takeAway(campaign, cave, who));
            attempts.add(() -> cover.cut(campaign, cave, who, List.of()));
            attempts.add(() -> places.open(campaign, cave, who, box(0, 0, 1200, 600), Optional.empty()));
            attempts.add(() -> places.open(campaign, cave, who, box(0, 0, 1200, 600), Optional.of(JON)));
            attempts.add(() -> places.close(campaign, cave, who, box(0, 0, 1200, 600), Optional.empty()));
            attempts.add(() -> walls.open(campaign, cave, who, door, true));
            attempts.add(() -> walls.demolish(campaign, cave, who, Set.of(door)));
            attempts.add(() -> walls.build(campaign, cave, who, List.of()));
        }

        assertThat(attempts)
                .allSatisfy(attempt ->
                        assertThatExceptionOfType(RefusedException.class).isThrownBy(attempt));
        assertThat(table.fogs.on(cave)).isEqualTo(before);
    }

    @Test
    void whatMakesNoSenseIsRefused() {
        refused(() -> places.open(campaign, cave, DM, box(0, 0, 10, 10), Optional.empty()), TabletopProblem.NO_FOG);
        cover.cover(campaign, cave, DM, false, false);
        refused(() -> places.open(campaign, cave, DM, "AAAA", Optional.empty()), TabletopProblem.AREA_NOT_VALID);
        refused(
                () -> places.open(campaign, cave, DM, box(0, 0, 10, 10), Optional.of(STRANGER)),
                TabletopProblem.READER_NOT_FOUND);
        refused(
                () -> places.open(campaign, cave, DM, box(0, 0, 10, 10), Optional.of(DM)),
                TabletopProblem.READER_NOT_FOUND);
        refused(() -> walls.open(campaign, cave, DM, door, true), TabletopProblem.WALL_NOT_FOUND);
        build();
        var solid = table.walls.on(cave).getFirst().id();
        refused(() -> walls.open(campaign, cave, DM, solid, true), TabletopProblem.WALL_NOT_VALID);
        refused(
                () -> walls.build(
                        campaign, cave, DM, List.of(wall(5, 5, 5, 5, Wall.Kind.WALL, new WallId(UUID.randomUUID())))),
                TabletopProblem.WALL_NOT_VALID);
    }

    @Test
    void whoeverLeavesLosesWhatWasOpenForThem() {
        cover.cover(campaign, cave, DM, false, false);
        places.open(campaign, cave, DM, box(900, 300, 1000, 400), Optional.of(LUCIA));

        new LeaveTokensBehind(table.desk, table.pieces, table.creatures, table.fogs).left(campaign, LUCIA);

        assertThat(table.fogs.on(cave).orElseThrow().asides()).isEmpty();
    }

    // What there is, and what each one sees

    private TokenId put(Creature creature, Point at) {
        var id = new TokenId(UUID.randomUUID());
        new PutToken(table.desk, table.looks, table.pieces, table.tokens, table.creatures)
                .execute(campaign, cave, DM, new PutToken.NewToken(id, creature, at, 0, false));
        return id;
    }

    /** The wall between the two rooms, and its door. */
    private void build() {
        walls.build(
                campaign,
                cave,
                DM,
                List.of(
                        wall(600, 0, 600, 300, Wall.Kind.WALL, new WallId(UUID.randomUUID())),
                        wall(600, 300, 600, 400, Wall.Kind.DOOR, door),
                        wall(600, 400, 600, 600, Wall.Kind.WALL, new WallId(UUID.randomUUID()))));
    }

    private static NewWall wall(double fromX, double fromY, double toX, double toY, Wall.Kind kind, WallId id) {
        return new NewWall(id, new Point(fromX, fromY), new Point(toX, toY), kind, false);
    }

    private static String box(double left, double top, double right, double bottom) {
        var mesh = Mesh.over(1200, 600);
        var painter = new Area.Painter(mesh);
        for (var row = 0; row < mesh.rows(); row++) {
            var middle = (row + 0.5) * mesh.cell();
            if (middle > top && middle < bottom) {
                painter.fill(row, left, right);
            }
        }
        return painter.done().toText();
    }

    private void moveTo(AccountId who, TokenId which, Point to) {
        var version = table.tokens.find(which).map(Token::version).orElseThrow();
        move.execute(campaign, cave, new Hand(who, "pc"), which, to, version);
    }

    private DrawingId draw(AccountId who, Point from, Point to) {
        var id = new DrawingId(UUID.randomUUID());
        new Draw(table.desk, table.drawings, table.told::add, CLOCK)
                .execute(
                        campaign,
                        cave,
                        who,
                        new NewDrawing(
                                id,
                                DrawingKind.LINE,
                                List.of(from, to),
                                "",
                                new Ink(Colour.RED, Thickness.MEDIUM, false),
                                false));
        return id;
    }

    private SeenMap seenBy(AccountId who) {
        return new ReadMap(table.desk, table.tables, table.tokens, table.drawings, table.walls, table.combats)
                .execute(campaign, cave, who);
    }

    private List<String> namesSeenBy(AccountId who) {
        return seenBy(who).tokens().stream()
                .map(SeenToken::creature)
                .map(creature -> creature.look().name())
                .toList();
    }

    private List<TokenId> fightersSeenBy(AccountId who) {
        return seenBy(who).combat().orElseThrow().fighters().stream()
                .map(fighter -> fighter.token())
                .toList();
    }

    private boolean sees(AccountId who, double x, double y) {
        return seenBy(who).fog().orElseThrow().clear().has(x, y);
    }

    private boolean knows(AccountId who, double x, double y) {
        return sees(who, x, y) || seenBy(who).fog().orElseThrow().dim().has(x, y);
    }

    private <T> List<T> told(AccountId who, Class<T> what) {
        return table.heardBy(who).stream()
                .filter(what::isInstance)
                .map(what::cast)
                .toList();
    }

    private static void refused(ThrowingCallable action, Reason reason) {
        assertThatExceptionOfType(RefusedException.class)
                .isThrownBy(action)
                .satisfies(refusal -> assertThat(refusal.reason()).isEqualTo(reason));
    }
}
