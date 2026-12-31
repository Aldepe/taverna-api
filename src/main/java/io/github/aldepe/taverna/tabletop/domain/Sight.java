package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.Area;
import io.github.aldepe.taverna.shared.Mesh;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.stream.DoubleStream;

/**
 * What somebody sees from a place. They look all around, and in each direction they see up to the first wall. The wall
 * itself is also seen, so the sight goes a bit into it.
 */
final class Sight {

    /** One look for each half of a degree is enough for the open. The corners of the walls have their own. */
    private static final int LOOKS = 720;

    private static final double JUST_BESIDE = 1e-5;
    /** Two walls that end at the same place do not leave a gap between them. */
    private static final double SLACK = 1e-9;

    private final Point eye;
    private final double reach;
    private final double into;
    private final List<Wall> walls;

    private Sight(Point eye, double reach, double into, List<Wall> walls) {
        this.eye = eye;
        this.reach = reach;
        this.into = into;
        this.walls = walls;
    }

    /** All the distances are in pixels of the image. */
    static Area from(Point eye, double reach, double into, List<Wall> walls, Mesh mesh) {
        var inTheWay = walls.stream()
                .filter(wall -> !wall.open() && distance(eye, wall) <= reach)
                .toList();
        return new Sight(eye, reach, into, inTheWay).over(mesh);
    }

    private Area over(Mesh mesh) {
        var angles = directions();
        var x = Arrays.stream(angles).map(Math::cos).toArray();
        var y = Arrays.stream(angles).map(Math::sin).toArray();
        var nearest = new double[angles.length];
        Arrays.fill(nearest, Double.POSITIVE_INFINITY);
        for (var wall : walls) {
            forEachTowards(wall, angles, i -> nearest[i] = Math.min(nearest[i], whereItMeets(wall, x[i], y[i])));
        }
        for (var i = 0; i < angles.length; i++) {
            var far = Math.min(reach, nearest[i] + into);
            x[i] = eye.x() + x[i] * far;
            y[i] = eye.y() + y[i] * far;
        }
        return fill(x, y, mesh);
    }

    private double[] directions() {
        var around = DoubleStream.iterate(-Math.PI, angle -> angle + 2 * Math.PI / LOOKS)
                .limit(LOOKS);
        var corners = walls.stream()
                .flatMap(wall -> List.of(wall.from(), wall.to()).stream())
                .mapToDouble(this::towards)
                .flatMap(angle -> DoubleStream.of(angle - JUST_BESIDE, angle, angle + JUST_BESIDE));
        return DoubleStream.concat(around, corners).sorted().toArray();
    }

    /** The looks that go between the two ends of a wall. The others cannot meet it, and there can be thousands. */
    private void forEachTowards(Wall wall, double[] angles, IntConsumer what) {
        var one = towards(wall.from());
        var other = towards(wall.to());
        var first = Math.min(one, other) - 2 * JUST_BESIDE;
        var last = Math.max(one, other) + 2 * JUST_BESIDE;
        if (last - first < Math.PI) {
            forEachBetween(first, last, angles, what);
        } else {
            // It is behind, where the angles begin again.
            forEachBetween(-Double.MAX_VALUE, first + 4 * JUST_BESIDE, angles, what);
            forEachBetween(last - 4 * JUST_BESIDE, Double.MAX_VALUE, angles, what);
        }
    }

    private static void forEachBetween(double first, double last, double[] angles, IntConsumer what) {
        var found = Arrays.binarySearch(angles, first);
        for (var i = found < 0 ? -found - 1 : found; i < angles.length && angles[i] <= last; i++) {
            what.accept(i);
        }
    }

    private double towards(Point place) {
        return Math.atan2(place.y() - eye.y(), place.x() - eye.x());
    }

    /** How far along this direction the wall is, or infinity if it is not there. Whoever is in a doorway sees both sides. */
    private double whereItMeets(Wall wall, double dx, double dy) {
        var ax = wall.from().x() - eye.x();
        var ay = wall.from().y() - eye.y();
        var wx = wall.to().x() - wall.from().x();
        var wy = wall.to().y() - wall.from().y();
        var across = dx * wy - dy * wx;
        if (across == 0) {
            return Double.POSITIVE_INFINITY;
        }
        var far = (ax * wy - ay * wx) / across;
        var along = (ax * dy - ay * dx) / across;
        return far > JUST_BESIDE && along >= -SLACK && along <= 1 + SLACK ? far : Double.POSITIVE_INFINITY;
    }

    /** The cells whose centre is inside of the outline, row by row. */
    private static Area fill(double[] x, double[] y, Mesh mesh) {
        var painter = new Area.Painter(mesh);
        var crossings = new ArrayList<List<Double>>();
        for (var row = 0; row < mesh.rows(); row++) {
            crossings.add(new ArrayList<>());
        }
        for (int i = 0, last = x.length - 1; i < x.length; last = i++) {
            var top = Math.min(y[i], y[last]);
            var bottom = Math.max(y[i], y[last]);
            var firstRow = Math.max(0, (int) Math.ceil(top / mesh.cell() - 0.5));
            for (var row = firstRow; row < mesh.rows(); row++) {
                var middle = (row + 0.5) * mesh.cell();
                if (middle >= bottom) {
                    break;
                }
                crossings.get(row).add(x[last] + (middle - y[last]) * (x[i] - x[last]) / (y[i] - y[last]));
            }
        }
        for (var row = 0; row < mesh.rows(); row++) {
            var inOrder = crossings.get(row).stream().mapToDouble(each -> each).toArray();
            Arrays.sort(inOrder);
            for (var i = 0; i + 1 < inOrder.length; i += 2) {
                painter.fill(row, inOrder[i], inOrder[i + 1]);
            }
        }
        return painter.done();
    }

    private static double distance(Point from, Wall wall) {
        var wx = wall.to().x() - wall.from().x();
        var wy = wall.to().y() - wall.from().y();
        var along = ((from.x() - wall.from().x()) * wx + (from.y() - wall.from().y()) * wy) / (wx * wx + wy * wy);
        var nearest = Math.clamp(along, 0, 1);
        return Math.hypot(
                from.x() - wall.from().x() - wx * nearest,
                from.y() - wall.from().y() - wy * nearest);
    }
}
