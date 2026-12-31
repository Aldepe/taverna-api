package io.github.aldepe.taverna.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class AreaTest {

    private enum Problem implements Reason {
        NOT_VALID;

        @Override
        public Kind kind() {
            return Kind.NOT_ACCEPTABLE;
        }

        @Override
        public String explanation() {
            return name();
        }
    }

    /** Ten cells wide and five high, each one of four pixels. */
    private static final Mesh SMALL = new Mesh(38, 20, 4);

    @ParameterizedTest
    @CsvSource({
        "100, 80, 4, 25, 20, 1, 1",
        "2048, 1300, 4, 512, 325, 4, 3",
        "2049, 1300, 8, 257, 163, 5, 3",
        "4096, 2731, 8, 512, 342, 8, 6",
        "8192, 5461, 16, 512, 342, 16, 11"
    })
    void theCellsAreAsSmallAsTheImageAllows(
            int width, int height, int cell, int columns, int rows, int pieceColumns, int pieceRows) {
        var mesh = Mesh.over(width, height);

        assertThat(mesh.cell()).isEqualTo(cell);
        assertThat(mesh.columns()).isEqualTo(columns);
        assertThat(mesh.rows()).isEqualTo(rows);
        assertThat(mesh.pieceColumns()).isEqualTo(pieceColumns);
        assertThat(mesh.pieceRows()).isEqualTo(pieceRows);
    }

    @Test
    void aRowIsFilledWithTheCellsWhoseMiddleIsInside() {
        var painter = new Area.Painter(SMALL);
        painter.fill(1, 6, 13.9);
        painter.fill(4, -100, 5.9);
        var area = painter.done();

        assertThat(area.toString()).isEqualTo("3 of 50 cells");
        assertThat(area.has(7, 4)).isTrue();
        assertThat(area.has(11.9, 7.9)).isTrue();
        assertThat(area.has(12, 7)).as("its middle is at 14").isFalse();
        assertThat(area.has(0, 19)).isTrue();
        assertThat(area.has(500, 500)).as("outside, it is the last one").isFalse();
    }

    @Test
    void addingAndTakingAwayGivesAnotherOne() {
        var left = part(0, 15);
        var right = part(16, 38);

        assertThat(left.with(right)).isEqualTo(Area.all(SMALL));
        assertThat(Area.all(SMALL).without(right)).isEqualTo(left).hasSameHashCodeAs(left);
        assertThat(left.without(left).isEmpty()).isTrue();
        assertThat(left).as("it has not changed").isEqualTo(part(0, 15));
    }

    @Test
    void twoImagesDoNotMix() {
        assertThatThrownBy(() -> Area.none(SMALL).with(Area.none(new Mesh(40, 20, 4))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void itTravelsAndComesBackTheSame() {
        for (var area : new Area[] {Area.none(SMALL), Area.all(SMALL), part(6, 13), part(0, 9), part(20, 38)}) {
            assertThat(Area.read(SMALL, area.toText(), Problem.NOT_VALID)).isEqualTo(area);
            assertThat(Area.of(SMALL, area.toBytes())).isEqualTo(area);
        }
        assertThat(bytes(Area.none(SMALL))).containsExactly(50);
        assertThat(bytes(Area.all(SMALL))).containsExactly(0, 50);
        var big = Mesh.over(8192, 5461);
        assertThat(bytes(Area.all(big))).as("175104 cells in").containsExactly(0, 0x80, 0xD8, 0x0A);
        assertThat(Area.read(big, Area.all(big).toText(), Problem.NOT_VALID)).isEqualTo(Area.all(big));
    }

    /** Nothing, too few cells, too many of them, one that does not end, a very long one, and something else. */
    @ParameterizedTest
    @ValueSource(strings = {"", "MQ==", "MgE=", "gA==", "/////////////w==", "no es base 64"})
    void whatIsNotAnAreaOfThisImageIsRefused(String text) {
        assertThatThrownBy(() -> Area.read(SMALL, text, Problem.NOT_VALID)).isInstanceOf(RefusedException.class);
    }

    @Test
    void eachPieceOfTheImageKnowsWhatIsSeenOfIt() {
        var mesh = Mesh.over(1300, 600);
        var painter = new Area.Painter(mesh);
        for (var row = 0; row < 10; row++) {
            painter.fill(row, 500, 530);
        }
        var area = painter.done();
        var all = Area.all(mesh);

        assertThat(area.touches(0, 0)).isTrue();
        assertThat(area.touches(1, 0)).isTrue();
        assertThat(area.touches(2, 0)).isFalse();
        assertThat(area.touches(0, 1)).isFalse();
        assertThat(area.fills(0, 0)).isFalse();
        assertThat(all.fills(2, 1)).as("the last one is smaller").isTrue();
        assertThat(area.printOf(0, 0)).isNotEqualTo(area.printOf(1, 0)).isNotEqualTo(all.printOf(0, 0));
        assertThat(area.printOf(2, 0)).isEqualTo(Area.none(mesh).printOf(2, 0));
    }

    /** The web does the same sum, and it has the same numbers in its tests. */
    @Test
    void theWebAndTheServerAgreeOnTheSum() {
        var mesh = Mesh.over(600, 40);
        var painter = new Area.Painter(mesh);
        for (var row = 2; row < 7; row++) {
            painter.fill(row, 100 + 10 * row, 560);
        }

        assertThat(painter.done().toText()).isEqualTo("ygJuKmwtaS9nMmTMAw==");
        assertThat(painter.done().printOf(0, 0)).isEqualTo("695db80e");
        assertThat(painter.done().printOf(1, 0)).isEqualTo("5aa9a363");
    }

    private static Area part(double from, double to) {
        var painter = new Area.Painter(SMALL);
        for (var row = 0; row < SMALL.rows(); row++) {
            painter.fill(row, from, to);
        }
        return painter.done();
    }

    private static int[] bytes(Area area) {
        var raw = Base64.getDecoder().decode(area.toText());
        var numbers = new int[raw.length];
        for (var i = 0; i < raw.length; i++) {
            numbers[i] = Byte.toUnsignedInt(raw[i]);
        }
        return numbers;
    }
}
