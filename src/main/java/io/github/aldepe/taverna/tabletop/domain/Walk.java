package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.Area;
import io.github.aldepe.taverna.shared.Mesh;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.Optional;
import java.util.function.IntConsumer;
import java.util.stream.IntStream;

/**
 * The way from a place to another one, cell by cell, without going through any wall and without leaving what somebody
 * knows. Otherwise, a player could see what is behind a wall by leaving their character there.
 */
final class Walk {

    private static final int NOWHERE = -1;

    private final Mesh mesh;
    private final Area known;
    /** Between a cell and the next one to the right, or the one below. */
    private final BitSet closedToTheRight = new BitSet();

    private final BitSet closedBelow = new BitSet();

    private Walk(Area known, List<Wall> walls) {
        this.mesh = known.mesh();
        this.known = known;
        walls.stream().filter(wall -> !wall.open()).forEach(this::close);
    }

    /** All the places on the way, with both ends. Nothing when there is no way. */
    static Optional<List<Point>> between(Point from, Point to, Area known, List<Wall> walls) {
        return new Walk(known, walls).from(from, to);
    }

    /** A wall is only in the way where it passes between the centres of two cells. */
    private void close(Wall wall) {
        var a = wall.from();
        var b = wall.to();
        crossings(a.y(), b.y(), mesh.rows()).forEach(row -> {
            var column = before(a.x() + (middleOf(row) - a.y()) * (b.x() - a.x()) / (b.y() - a.y()));
            if (column >= 0 && column < mesh.columns()) {
                closedToTheRight.set(row * mesh.columns() + column);
            }
        });
        crossings(a.x(), b.x(), mesh.columns()).forEach(column -> {
            var row = before(a.y() + (middleOf(column) - a.x()) * (b.y() - a.y()) / (b.x() - a.x()));
            if (row >= 0 && row < mesh.rows()) {
                closedBelow.set(row * mesh.columns() + column);
            }
        });
    }

    /** The rows or the columns whose middle is between these two places. */
    private IntStream crossings(double one, double other, int howMany) {
        var first = Math.max(0, before(Math.min(one, other)) + 1);
        var last = Math.min(howMany - 1, before(Math.max(one, other)));
        return IntStream.rangeClosed(first, last);
    }

    private double middleOf(int index) {
        return (index + 0.5) * mesh.cell();
    }

    /** The last one whose middle is not after this place. */
    private int before(double place) {
        return (int) Math.floor(place / mesh.cell() - 0.5);
    }

    private Optional<List<Point>> from(Point from, Point to) {
        var start = cellOf(from);
        var end = cellOf(to);
        var cameFrom = new int[mesh.size()];
        Arrays.fill(cameFrom, NOWHERE);
        cameFrom[start] = start;
        var next = new ArrayDeque<>(List.of(start));
        while (!next.isEmpty() && cameFrom[end] == NOWHERE) {
            int cell = next.remove();
            forEachBeside(cell, other -> {
                if (cameFrom[other] == NOWHERE && known.hasCell(other % mesh.columns(), other / mesh.columns())) {
                    cameFrom[other] = cell;
                    next.add(other);
                }
            });
        }
        return cameFrom[end] == NOWHERE ? Optional.empty() : Optional.of(steps(cameFrom, start, end));
    }

    private void forEachBeside(int cell, IntConsumer what) {
        var columns = mesh.columns();
        if (cell % columns < columns - 1 && !closedToTheRight.get(cell)) {
            what.accept(cell + 1);
        }
        if (cell % columns > 0 && !closedToTheRight.get(cell - 1)) {
            what.accept(cell - 1);
        }
        if (cell + columns < mesh.size() && !closedBelow.get(cell)) {
            what.accept(cell + columns);
        }
        if (cell >= columns && !closedBelow.get(cell - columns)) {
            what.accept(cell - columns);
        }
    }

    private List<Point> steps(int[] cameFrom, int start, int end) {
        return IntStream.iterate(end, cell -> cell != start, cell -> cameFrom[cell])
                .mapToObj(cell -> new Point(middleOf(cell % mesh.columns()), middleOf(cell / mesh.columns())))
                .toList()
                .reversed();
    }

    private int cellOf(Point place) {
        var column = Math.clamp((long) (place.x() / mesh.cell()), 0, mesh.columns() - 1);
        var row = Math.clamp((long) (place.y() / mesh.cell()), 0, mesh.rows() - 1);
        return row * mesh.columns() + column;
    }
}
