package io.github.aldepe.taverna.heroes.domain;

import io.github.aldepe.taverna.shared.RefusedException;
import java.util.stream.IntStream;

/** The coins of somebody, from the least valuable to the most. */
public record Purse(int copper, int silver, int electrum, int gold, int platinum) {

    public static final Purse EMPTY = new Purse(0, 0, 0, 0, 0);

    private static final int MOST = 10_000_000;
    /** A hundred of them weigh a kilo. */
    private static final double KILOS_OF_A_COIN = 0.01;

    public Purse {
        if (IntStream.of(copper, silver, electrum, gold, platinum).anyMatch(coins -> coins < 0 || coins > MOST)) {
            throw new RefusedException(HeroProblem.HERO_NOT_VALID);
        }
    }

    public Purse with(Purse more) {
        return new Purse(
                copper + more.copper,
                silver + more.silver,
                electrum + more.electrum,
                gold + more.gold,
                platinum + more.platinum);
    }

    boolean isEmpty() {
        return equals(EMPTY);
    }

    double kilos() {
        return ((double) copper + silver + electrum + gold + platinum) * KILOS_OF_A_COIN;
    }
}
