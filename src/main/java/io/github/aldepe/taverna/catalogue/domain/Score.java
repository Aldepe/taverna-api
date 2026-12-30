package io.github.aldepe.taverna.catalogue.domain;

import io.github.aldepe.taverna.shared.RefusedException;

/** One of the six abilities, with what it adds to a saving throw. */
public record Score(int score, int save) {

    public static final Score AVERAGE = new Score(10, 0);

    private static final int MOST = 30;
    private static final int BIGGEST_BONUS = 40;

    public Score {
        if (score < 1 || score > MOST || Math.abs(save) > BIGGEST_BONUS) {
            throw new RefusedException(CatalogueProblem.MONSTER_NOT_VALID);
        }
    }
}
