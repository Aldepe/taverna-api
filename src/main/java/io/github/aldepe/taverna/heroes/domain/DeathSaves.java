package io.github.aldepe.taverna.heroes.domain;

import io.github.aldepe.taverna.shared.RefusedException;

/** How somebody who has fallen is fighting against death. With three of one of them, it is over. */
public record DeathSaves(int successes, int failures) {

    public static final DeathSaves NONE = new DeathSaves(0, 0);
    public static final int ENOUGH = 3;

    private static final int DIFFICULTY = 10;
    private static final int MIRACLE = 20;

    public DeathSaves {
        if (successes < 0 || successes > ENOUGH || failures < 0 || failures > ENOUGH) {
            throw new RefusedException(HeroProblem.HERO_NOT_VALID);
        }
    }

    /** Somebody who gets a 20 is back on their feet, and there is nothing else to count. */
    public DeathSaves after(int natural, int total) {
        if (natural == MIRACLE) {
            return NONE;
        }
        if (natural == 1) {
            return failing(2);
        }
        return total >= DIFFICULTY ? new DeathSaves(Math.min(ENOUGH, successes + 1), failures) : failing(1);
    }

    public DeathSaves failing(int times) {
        return new DeathSaves(successes, Math.min(ENOUGH, failures + times));
    }

    public static boolean bringsBack(int natural) {
        return natural == MIRACLE;
    }
}
