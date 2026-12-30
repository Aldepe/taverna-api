package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.RefusedException;

/** The points that somebody has left. The temporary ones are lost first, and no cure brings them back. */
public record Health(int max, int current, int temporary) {

    public static final int MOST = 9999;

    private static final int STEP = 5;
    private static final int WHOLE = 100;

    public Health {
        if (max < 1 || max > MOST || current < 0 || current > max || temporary < 0 || temporary > MOST) {
            throw new RefusedException(TabletopProblem.HEALTH_NOT_VALID);
        }
    }

    public static Health full(int max) {
        return new Health(max, max, 0);
    }

    public Health hurt(int points) {
        var fromTemporary = Math.min(temporary, points);
        return new Health(max, Math.max(0, current - (points - fromTemporary)), temporary - fromTemporary);
    }

    public Health healed(int points) {
        return new Health(max, Math.min(max, current + points), temporary);
    }

    /** They do not add up. Whoever gets some and already had others keeps one of the two. */
    public Health protectedBy(int points) {
        return new Health(max, current, points);
    }

    /** Whoever was unhurt still is. */
    public Health upTo(int newMax) {
        return new Health(newMax, current == max ? newMax : Math.min(current, newMax), temporary);
    }

    /** When somebody can have more points, they get those too, as when they go up a level. */
    Health grownTo(int newMax) {
        return newMax > max ? new Health(newMax, current + newMax - max, temporary) : upTo(newMax);
    }

    /** Gives back what a blow took away, or takes away what it gave. */
    Health without(Blow blow) {
        return new Health(
                max,
                Math.clamp((long) current - blow.health(), 0, max),
                Math.clamp((long) temporary - blow.temporary(), 0, MOST));
    }

    public boolean isGone() {
        return current == 0;
    }

    Wounds wounds() {
        if (current == 0) {
            return Wounds.DOWN;
        }
        if (current == max) {
            return Wounds.UNHURT;
        }
        if (current * 5 <= max) {
            return Wounds.ALMOST_DOWN;
        }
        return current * 2 <= max ? Wounds.BLOODIED : Wounds.HURT;
    }

    /** From 0 to 100. It goes in steps, so that nobody can count, and only somebody unhurt has all of it. */
    int part() {
        if (current == max) {
            return WHOLE;
        }
        var steps = Math.ceilDiv(current * (WHOLE / STEP), max);
        return Math.min(steps * STEP, WHOLE - STEP);
    }
}
