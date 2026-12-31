package io.github.aldepe.taverna.atlas.domain;

import io.github.aldepe.taverna.shared.Area;
import io.github.aldepe.taverna.shared.Mesh;
import io.github.aldepe.taverna.shared.RefusedException;
import java.util.List;
import java.util.Objects;

/**
 * What is known of a map with fog on it. The rest are lands where nobody has been. When the group travels, it gets to
 * know what there is up to so many pixels around.
 */
public record Explored(Area area, double reach) {

    /** A quarter of the biggest map. */
    private static final double FURTHEST = 2048;

    public Explored {
        Objects.requireNonNull(area, "area");
        if (!(reach >= 0 && reach <= FURTHEST)) {
            throw new RefusedException(AtlasProblem.REACH_NOT_VALID);
        }
    }

    public static Explored nothing(Mesh mesh, double reach) {
        return new Explored(Area.none(mesh), reach);
    }

    public boolean has(Spot spot) {
        return area.has(spot.x(), spot.y());
    }

    public Explored with(Area more) {
        return new Explored(area.with(more), reach);
    }

    public Explored without(Area less) {
        return new Explored(area.without(less), reach);
    }

    public Explored reaching(double newReach) {
        return new Explored(area, newReach);
    }

    /** After going by all these places, one after the other. */
    public Explored along(List<Spot> way) {
        if (reach == 0) {
            return this;
        }
        var painter = new Area.Painter(area.mesh());
        around(painter, way.getFirst());
        for (var i = 1; i < way.size(); i++) {
            var from = way.get(i - 1);
            var to = way.get(i);
            // The round marks are so near that nobody can tell them apart.
            var each = Math.max(reach / 4, area.mesh().cell() / 2.0);
            var steps = (int) Math.ceil(Math.hypot(to.x() - from.x(), to.y() - from.y()) / each);
            for (var step = 1; step <= steps; step++) {
                var done = (double) step / steps;
                around(painter, new Spot(from.x() + (to.x() - from.x()) * done, from.y() + (to.y() - from.y()) * done));
            }
        }
        return with(painter.done());
    }

    private void around(Area.Painter painter, Spot middle) {
        var cell = area.mesh().cell();
        var first = Math.max(0, (int) Math.floor((middle.y() - reach) / cell));
        var last = Math.min(area.mesh().rows() - 1, (int) Math.ceil((middle.y() + reach) / cell));
        for (var row = first; row <= last; row++) {
            var down = (row + 0.5) * cell - middle.y();
            if (Math.abs(down) <= reach) {
                var wide = Math.sqrt(reach * reach - down * down);
                painter.fill(row, middle.x() - wide, middle.x() + wide);
            }
        }
    }
}
