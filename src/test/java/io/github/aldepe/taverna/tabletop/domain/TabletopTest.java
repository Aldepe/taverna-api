package io.github.aldepe.taverna.tabletop.domain;

import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.DRAWING_NOT_VALID;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.GRID_NOT_VALID;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.PLACE_NOT_VALID;
import static io.github.aldepe.taverna.tabletop.domain.TabletopProblem.TOKEN_NOT_VALID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.RefusedException;
import java.time.Instant;
import java.util.Collections;
import java.util.Optional;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class TabletopTest {

    private static final Instant NOW = Instant.parse("2026-12-29T18:00:00Z");
    private static final Grid GRID = new Grid(GridKind.SQUARE, 100, new Point(0, 0), true, 1.5);

    @ParameterizedTest
    @CsvSource({"500, 300, 500, 300", "-20, 300, 0, 300", "2500, 1501, 2400, 1500"})
    void nothingFallsOffTheMap(double x, double y, double insideX, double insideY) {
        var map = BattleMap.createdAt(NOW, CampaignId.random(), "La costa", ImageId.random(), 2400, 1500, GRID);

        assertThat(map.inside(new Point(x, y))).isEqualTo(new Point(insideX, insideY));
    }

    @ParameterizedTest
    @ValueSource(doubles = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY})
    void aPlaceIsARealNumber(double number) {
        refused(() -> new Point(number, 0), PLACE_NOT_VALID);
        refused(() -> new Point(0, number), PLACE_NOT_VALID);
    }

    @ParameterizedTest
    @CsvSource({"0, 1.5", "7.9, 1.5", "4097, 1.5", "NaN, 1.5", "100, 0", "100, -1.5", "100, 10001", "100, NaN"})
    void aGridHasToFitTheMap(double size, double metres) {
        refused(() -> new Grid(GridKind.HEX_ROWS, size, new Point(0, 0), true, metres), GRID_NOT_VALID);
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.5, 1, 2, 3, 4, 10})
    void aTokenTakesUpHalfASquareOrSeveral(double size) {
        assertThat(look("Trasgo", size).size()).isEqualTo(size);
    }

    @ParameterizedTest
    @ValueSource(doubles = {0, -1, 0.25, 1.5, 11, Double.NaN})
    void butNotAnyOtherSize(double size) {
        refused(() -> look("Trasgo", size), TOKEN_NOT_VALID);
    }

    @Test
    void aTokenNeedsAShortName() {
        refused(() -> look("  ", 1), TOKEN_NOT_VALID);
        refused(() -> look("x".repeat(41), 1), TOKEN_NOT_VALID);
        assertThat(look("  Sir   Aldric ", 1).name()).isEqualTo("Sir Aldric");
    }

    @ParameterizedTest
    @CsvSource({"45, 45", "360, 0", "405, 45", "-90, 270"})
    void aTurnIsAlwaysLessThanAFullOne(int degrees, int rotation) {
        var token = Creatures.on(
                new MapId(UUID.randomUUID()), Creatures.monster(CampaignId.random(), "Trasgo", 7, 2), false);

        assertThat(token.turnedTo(degrees).rotation()).isEqualTo(rotation);
    }

    @ParameterizedTest
    @CsvSource({
        "FREEHAND, 1",
        "FREEHAND, 1001",
        "LINE, 1",
        "LINE, 3",
        "ARROW, 1",
        "RECTANGLE, 3",
        "CIRCLE, 1",
        "POLYGON, 2",
        "POLYGON, 51",
        "TEXT, 0",
        "TEXT, 2"
    })
    void eachDrawingHasItsPoints(DrawingKind kind, int points) {
        refused(() -> drawing(kind, points, kind == DrawingKind.TEXT ? "Aquí" : ""), DRAWING_NOT_VALID);
    }

    @Test
    void onlyATextHasWords() {
        assertThat(drawing(DrawingKind.TEXT, 1, " Sala  del trono ").words()).isEqualTo("Sala del trono");
        refused(() -> drawing(DrawingKind.TEXT, 1, " "), DRAWING_NOT_VALID);
        refused(() -> drawing(DrawingKind.LINE, 2, "Sala del trono"), DRAWING_NOT_VALID);
    }

    @Test
    void theStampOfAChangeAlwaysGrowsAlsoWhenTheClockGoesBack() {
        var first = GameTable.empty(CampaignId.random()).changedAt(NOW);
        var second = first.changedAt(NOW.minusSeconds(3600));

        assertThat(first.stamp()).isEqualTo(NOW.toEpochMilli());
        assertThat(second.stamp()).isEqualTo(first.stamp() + 1);
    }

    private static Look look(String name, double size) {
        return new Look(name, Optional.empty(), size, Optional.empty());
    }

    private static Drawing drawing(DrawingKind kind, int points, String words) {
        return new Drawing(
                new DrawingId(UUID.randomUUID()),
                new MapId(UUID.randomUUID()),
                Optional.of(AccountId.random()),
                kind,
                Collections.nCopies(points, new Point(1, 1)),
                words,
                new Ink(Colour.RED, Thickness.MEDIUM, false),
                false,
                false,
                Witnesses.EVERYBODY,
                NOW);
    }

    private static void refused(ThrowingCallable action, TabletopProblem reason) {
        assertThatExceptionOfType(RefusedException.class).isThrownBy(action).returns(reason, RefusedException::reason);
    }
}
