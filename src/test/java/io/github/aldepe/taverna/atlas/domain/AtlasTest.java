package io.github.aldepe.taverna.atlas.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.aldepe.taverna.atlas.domain.AtlasNews.WorldMapGone;
import io.github.aldepe.taverna.atlas.domain.AtlasNews.WorldMapNews;
import io.github.aldepe.taverna.atlas.domain.Route.Surface;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.Area;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.Mesh;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Viewer;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** A coast of 2000 by 1000 pixels: the harbour, the lighthouse to the right of it, and a cave further away. */
class AtlasTest {

    private static final Viewer DM = new Viewer(AccountId.random(), true);
    private static final Viewer JON = new Viewer(AccountId.random(), false);
    private static final CampaignId CAMPAIGN = CampaignId.random();
    private static final Mesh MESH = Mesh.over(2000, 1000);

    private final PageId harbour = new PageId(UUID.randomUUID());
    private final PageId lighthouse = new PageId(UUID.randomUUID());
    private final PageId cave = new PageId(UUID.randomUUID());
    private final Route road = route(harbour, lighthouse, new Spot(500, 300));
    private final Route path = route(lighthouse, cave, new Spot(1200, 700), new Spot(1300, 800));

    /** What the players have been told about. */
    private final Set<PageId> known = new HashSet<>(Set.of(harbour, lighthouse));

    private final WorldMap coast = new WorldMap(
            new WorldMapId(UUID.randomUUID()),
            CAMPAIGN,
            "Costa de Sal",
            new ImageId(UUID.randomUUID()),
            2000,
            1000,
            Optional.of(cave),
            Optional.of(120.0),
            true,
            Optional.empty(),
            Instant.EPOCH,
            4);

    private static Route route(PageId from, PageId to, Spot... bends) {
        return new Route(new RouteId(UUID.randomUUID()), from, to, List.of(bends), Surface.LAND);
    }

    private static Pin pin(PageId place, double x, double y) {
        return new Pin(place, new Spot(x, y), Mark.CITY, 1, 0);
    }

    private OpenWorldMap open(WorldMap map, Optional<Banner> banner) {
        // What was known then, although it changes later.
        var now = Set.copyOf(known);
        return new OpenWorldMap(
                map,
                List.of(pin(harbour, 200, 200), pin(lighthouse, 900, 400), pin(cave, 1500, 900)),
                List.of(road, path),
                banner,
                (viewer, place) -> viewer.dm() || now.contains(place));
    }

    private OpenWorldMap open(WorldMap map) {
        return open(map, Optional.empty());
    }

    private WorldMap covered(Area explored) {
        return coast.exploring(Optional.of(new Explored(explored, 150)));
    }

    /** Everything from a side to the other, up to so many pixels from the left. */
    private static Area upTo(double x) {
        var painter = new Area.Painter(MESH);
        for (var row = 0; row < MESH.rows(); row++) {
            painter.fill(row, 0, x);
        }
        return painter.done();
    }

    private static List<PageId> placesOf(SeenWorldMap seen) {
        return seen.pins().stream().map(Pin::place).toList();
    }

    @Test
    void aPlayerOnlySeesTheMapsThatTheDmHasShown() {
        var hidden = open(coast.edited("Costa de Sal", Optional.empty(), Optional.empty(), false, 4));

        assertThat(hidden.seenBy(JON)).isEmpty();
        assertThat(hidden.seenBy(DM)).isPresent();
    }

    @Test
    void aPlayerDoesNotEvenKnowThatThereAreOtherPlaces() {
        var seen = open(coast).seenBy(JON).orElseThrow();

        assertThat(placesOf(seen)).containsExactly(harbour, lighthouse);
        assertThat(seen.routes()).containsExactly(road);
        assertThat(seen.map().place())
                .as("the map of the cave, when nobody has heard about it")
                .isEmpty();
        assertThat(seen.map().version())
                .as("it would say that the DM has changed something")
                .isZero();
        var whole = open(coast).seenBy(DM).orElseThrow();
        assertThat(placesOf(whole)).containsExactly(harbour, lighthouse, cave);
        assertThat(whole.routes()).containsExactly(road, path);
        assertThat(whole.map()).isEqualTo(coast);
    }

    @Test
    void theFogCoversThePlacesThatTheyKnowToo() {
        known.add(cave);

        assertThat(placesOf(open(covered(upTo(1000))).seenBy(JON).orElseThrow()))
                .containsExactly(harbour, lighthouse);
        assertThat(placesOf(open(covered(upTo(600))).seenBy(JON).orElseThrow())).containsExactly(harbour);
    }

    @Test
    void aRouteDoesNotGiveAwayWhatIsUnderTheFog() {
        var withoutTheMiddle =
                upTo(1000).without(Area.of(MESH, upTo(600).without(upTo(400)).toBytes()));

        var seen = open(covered(withoutTheMiddle)).seenBy(JON).orElseThrow();

        assertThat(placesOf(seen)).containsExactly(harbour, lighthouse);
        assertThat(seen.routes()).isEmpty();
    }

    @Test
    void theyKnowWhereTheyAreButNotHowItIsCalled() {
        var there = Optional.of(new Banner(coast.id(), new Spot(1500, 900), Optional.of(cave)));

        var banner = open(coast, there).seenBy(JON).orElseThrow().banner().orElseThrow();

        assertThat(banner.at()).isEqualTo(new Spot(1500, 900));
        assertThat(banner.place()).isEmpty();
        assertThat(open(coast, there).seenBy(DM).orElseThrow().banner()).isEqualTo(there);
    }

    @Test
    void howFarTheySeeIsSomethingOfTheDm() {
        var map = open(covered(upTo(1000)));

        assertThat(map.seenBy(JON).orElseThrow().map().explored().orElseThrow().reach())
                .isZero();
        assertThat(map.seenBy(DM).orElseThrow().map().explored().orElseThrow().reach())
                .isEqualTo(150);
    }

    private Optional<AtlasNews> toldTo(Viewer viewer, OpenWorldMap before, OpenWorldMap after, Spot... way) {
        return new WorldMapChanged(
                        CAMPAIGN, coast.id(), Optional.ofNullable(before), Optional.ofNullable(after), List.of(way))
                .seenBy(viewer);
    }

    @Test
    void whenSomeLandsAreUncoveredThePlacesOnThemAppear() {
        var before = open(covered(upTo(600)));
        var after = open(covered(upTo(1000)));

        var news = (WorldMapNews) toldTo(JON, before, after).orElseThrow();

        assertThat(news.map()).isPresent();
        assertThat(news.pins()).extracting(Pin::place).containsExactly(lighthouse);
        assertThat(news.routes()).containsExactly(road);
        assertThat(news.pinsGone()).isEmpty();
        var back = (WorldMapNews) toldTo(JON, after, before).orElseThrow();
        assertThat(back.pinsGone()).containsExactly(lighthouse);
        assertThat(back.routesGone()).containsExactly(road.id());
        assertThat(((WorldMapNews) toldTo(DM, before, after).orElseThrow()).pins())
                .as("they were already there")
                .isEmpty();
    }

    @Test
    void whatAPlayerCannotSeeIsNotEvenMentioned() {
        var before = open(coast);
        var other = new OpenWorldMap(
                coast.edited("Costa de Sal", Optional.of(cave), Optional.of(120.0), true, 4),
                before.pins().stream()
                        .map(pin -> pin.place().equals(cave) ? pin(cave, 1600, 900) : pin)
                        .toList(),
                before.routes(),
                Optional.empty(),
                before.known());

        assertThat(toldTo(JON, before, other)).isEmpty();
        assertThat(toldTo(DM, before, other)).isPresent();
    }

    @Test
    void aMapThatIsNotShownAnyMoreGoes() {
        var hidden = open(coast.edited("Costa de Sal", Optional.empty(), Optional.empty(), false, 4));

        assertThat(toldTo(JON, open(coast), hidden)).contains(new WorldMapGone(coast.id()));
        assertThat(toldTo(JON, hidden, null)).isEmpty();
        assertThat(toldTo(DM, hidden, null)).contains(new WorldMapGone(coast.id()));
    }

    @Test
    void whenTheGroupMovesEverybodySeesByWhere() {
        var here = open(coast, Optional.of(new Banner(coast.id(), new Spot(200, 200), Optional.of(harbour))));
        var there = open(coast, Optional.of(new Banner(coast.id(), new Spot(900, 400), Optional.of(lighthouse))));

        var news = (WorldMapNews)
                toldTo(JON, here, there, new Spot(200, 200), new Spot(900, 400)).orElseThrow();

        assertThat(news.banner().orElseThrow().place()).contains(lighthouse);
        assertThat(news.way()).containsExactly(new Spot(200, 200), new Spot(900, 400));
        assertThat(((WorldMapNews) toldTo(JON, there, open(coast)).orElseThrow()).bannerGone())
                .isTrue();
    }

    @Test
    void theRoutesGoOneAfterTheOther() {
        var map = open(coast);

        assertThat(map.along(harbour, List.of(road.id(), path.id()), cave).orElseThrow())
                .containsExactly(
                        new Spot(200, 200),
                        new Spot(500, 300),
                        new Spot(900, 400),
                        new Spot(1200, 700),
                        new Spot(1300, 800),
                        new Spot(1500, 900));
        assertThat(map.along(cave, List.of(path.id()), lighthouse).orElseThrow())
                .as("and the other way round")
                .containsExactly(new Spot(1500, 900), new Spot(1300, 800), new Spot(1200, 700), new Spot(900, 400));
        assertThat(map.along(harbour, List.of(path.id()), cave)).isEmpty();
        assertThat(map.along(harbour, List.of(road.id()), cave)).isEmpty();
        assertThat(map.along(harbour, List.of(new RouteId(UUID.randomUUID())), cave))
                .isEmpty();
    }

    @Test
    void theLandsAroundTheWayAreKnown() {
        var explored = Explored.nothing(MESH, 100).along(List.of(new Spot(200, 200), new Spot(900, 200)));

        assertThat(explored.has(new Spot(200, 200))).isTrue();
        assertThat(explored.has(new Spot(550, 290))).isTrue();
        assertThat(explored.has(new Spot(550, 320))).isFalse();
        assertThat(explored.has(new Spot(990, 200))).isTrue();
        assertThat(explored.has(new Spot(985, 285)))
                .as("it is round at the end")
                .isFalse();
        assertThat(explored.has(new Spot(1100, 200))).isFalse();
        assertThat(Explored.nothing(MESH, 0)
                        .along(List.of(new Spot(200, 200)))
                        .area()
                        .isEmpty())
                .as("when only the DM uncovers them")
                .isTrue();
    }

    @Test
    void whatIsNotAMapIsRefused() {
        assertRefused(AtlasProblem.SPOT_NOT_VALID, () -> new Spot(Double.NaN, 0));
        assertRefused(AtlasProblem.PIN_NOT_VALID, () -> new Pin(harbour, new Spot(0, 0), Mark.CITY, 4, 0));
        assertRefused(AtlasProblem.PIN_NOT_VALID, () -> new Pin(harbour, new Spot(0, 0), Mark.REGION, 1, 91));
        assertRefused(AtlasProblem.ROUTE_NOT_VALID, () -> route(harbour, harbour));
        assertRefused(AtlasProblem.REACH_NOT_VALID, () -> Explored.nothing(MESH, -1));
        assertRefused(AtlasProblem.REACH_NOT_VALID, () -> Explored.nothing(MESH, Double.NaN));
        assertRefused(
                AtlasProblem.KILOMETRES_NOT_VALID,
                () -> coast.edited("Costa", Optional.empty(), Optional.of(0.0), true, 4));
        assertRefused(
                AtlasProblem.WORLD_MAP_CHANGED,
                () -> coast.edited("Costa", Optional.empty(), Optional.empty(), true, 3));
        assertRefused(
                AtlasProblem.WORLD_MAP_NAME_NOT_VALID,
                () -> coast.edited(" ", Optional.empty(), Optional.empty(), true, 4));
    }

    private static void assertRefused(AtlasProblem problem, Runnable something) {
        assertThatThrownBy(something::run)
                .isInstanceOfSatisfying(
                        RefusedException.class,
                        refused -> assertThat(refused.reason()).isEqualTo(problem));
    }
}
