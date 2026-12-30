package io.github.aldepe.taverna.tabletop.domain;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.aldepe.taverna.shared.Area;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.Mesh;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Two rooms of 200 pixels, one next to the other, with a door between them. */
class SightTest {

    private static final Mesh MESH = Mesh.over(500, 300);
    private static final MapId MAP = new MapId(UUID.randomUUID());
    private static final double FAR = 1000;

    private final Wall door = wall(250, 130, 250, 170, Wall.Kind.DOOR);
    private final List<Wall> house = List.of(
            wall(50, 50, 450, 50),
            wall(450, 50, 450, 250),
            wall(450, 250, 50, 250),
            wall(50, 250, 50, 50),
            wall(250, 50, 250, 130),
            wall(250, 170, 250, 250),
            door);

    @Test
    void aRoomIsSeenUpToItsWalls() {
        var seen = Sight.from(new Point(150, 150), FAR, 4, house, MESH);

        assertThat(sees(seen, 60, 60)).as("the corner").isTrue();
        assertThat(sees(seen, 240, 240)).isTrue();
        assertThat(sees(seen, 251, 100)).as("the wall itself").isTrue();
        assertThat(sees(seen, 300, 150)).as("behind the closed door").isFalse();
        assertThat(sees(seen, 40, 150)).as("outside of the house").isFalse();
        assertThat(sees(seen, 47, 47))
                .as("there is no gap where two walls meet")
                .isFalse();
    }

    @Test
    void throughAnOpenDoorOnlyAPartOfTheOtherRoomIsSeen() {
        var open = Stream.concat(house.stream().filter(wall -> wall != door), Stream.of(door.opened(true)))
                .toList();

        var seen = Sight.from(new Point(150, 150), FAR, 4, open, MESH);

        assertThat(sees(seen, 400, 150)).as("in front of the door").isTrue();
        assertThat(sees(seen, 440, 190)).as("the light opens like a fan").isTrue();
        assertThat(sees(seen, 270, 60)).as("behind the corner").isFalse();
    }

    @Test
    void inTheDarkItEndsWhereTheLightDoes() {
        var seen = Sight.from(new Point(150, 150), 60, 4, house, MESH);

        assertThat(sees(seen, 150, 205)).isTrue();
        assertThat(sees(seen, 150, 215)).isFalse();
        assertThat(sees(seen, 195, 195)).as("it is round").isFalse();
    }

    @Test
    void inTheOpenEverythingIsSeen() {
        assertThat(Sight.from(new Point(10, 290), FAR, 4, List.of(), MESH)).isEqualTo(Area.all(MESH));
    }

    @Test
    void whoeverIsInTheDoorwaySeesBothRooms() {
        var seen = Sight.from(new Point(250, 150), FAR, 4, house, MESH);

        assertThat(sees(seen, 150, 150)).isTrue();
        assertThat(sees(seen, 350, 150)).isTrue();
    }

    @Test
    void oneCannotWalkThroughAWallNorWhereNobodyHasBeen() {
        var everything = Area.all(MESH);
        var here = new Point(150, 150);
        var there = new Point(350, 150);
        var open = Stream.concat(house.stream().filter(wall -> wall != door), Stream.of(door.opened(true)))
                .toList();

        assertThat(Walk.between(here, there, everything, house)).isEmpty();
        assertThat(Walk.between(here, new Point(240, 60), everything, house)).isPresent();
        assertThat(Walk.between(here, there, everything, open)).hasValueSatisfying(way -> {
            assertThat(way).allMatch(place -> Math.abs(place.x() - 250) > 4 || Math.abs(place.y() - 150) < 22);
            assertThat(way.getLast().x()).isBetween(348.0, 352.0);
        });
        var onlyThisRoom = Sight.from(here, FAR, 4, house, MESH);
        assertThat(Walk.between(here, there, onlyThisRoom, open)).isEmpty();
        assertThat(Walk.between(here, here, onlyThisRoom, open))
                .hasValueSatisfying(way -> assertThat(way).isEmpty());
    }

    @Test
    void thereIsNoWayAroundTheCornersOfAClosedRoom() {
        var everything = Area.all(MESH);
        for (var shift = 0.0; shift < 4; shift += 0.5) {
            var moved = shift;
            var room = house.stream()
                    .map(wall -> wall(
                            wall.from().x() + moved,
                            wall.from().y() + moved,
                            wall.to().x() + moved,
                            wall.to().y() + moved))
                    .toList();
            assertThat(Walk.between(new Point(150, 150), new Point(20, 20), everything, room))
                    .as("with the walls " + shift + " pixels further")
                    .isEmpty();
        }
    }

    /** The biggest map with a lot of walls, because this happens each time that somebody moves. */
    @Test
    void lookingAroundIsQuick() {
        var big = Mesh.over(8192, 5461);
        var labyrinth = Stream.iterate(0, i -> i + 1)
                .limit(600)
                .map(i -> wall(
                        i % 30 * 270 + 20,
                        i / 30 * 270 + 20,
                        i % 30 * 270 + 20 + i % 2 * 200,
                        i / 30 * 270 + 220 - i % 2 * 200))
                .toList();
        for (var warmUp = 0; warmUp < 20; warmUp++) {
            Sight.from(new Point(4000, 2700), FAR * 9, 40, labyrinth, big);
        }

        var start = System.nanoTime();
        for (var look = 0; look < 10; look++) {
            Sight.from(new Point(4000 + look, 2700), FAR * 9, 40, labyrinth, big);
        }

        assertThat((System.nanoTime() - start) / 10_000_000.0)
                .as("milliseconds for each look")
                .isLessThan(60);
    }

    private static boolean sees(Area area, double x, double y) {
        return area.has(x, y);
    }

    private static Wall wall(double fromX, double fromY, double toX, double toY) {
        return wall(fromX, fromY, toX, toY, Wall.Kind.WALL);
    }

    private static Wall wall(double fromX, double fromY, double toX, double toY, Wall.Kind kind) {
        return new Wall(new WallId(UUID.randomUUID()), MAP, new Point(fromX, fromY), new Point(toX, toY), kind, false);
    }
}
