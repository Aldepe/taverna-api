package io.github.aldepe.taverna.encounters.domain;

import io.github.aldepe.taverna.shared.RefusedException;

/** Who the encounter is for. How hard it is depends on this. */
public record Party(int characters, int level) {

    private static final int MOST_CHARACTERS = 12;
    private static final int HIGHEST_LEVEL = 20;

    public Party {
        if (characters < 1 || characters > MOST_CHARACTERS || level < 1 || level > HIGHEST_LEVEL) {
            throw new RefusedException(EncounterProblem.PARTY_NOT_VALID);
        }
    }

    /** Until the DM says something else. */
    public static Party of(int players) {
        return new Party(Math.clamp(players, 1, MOST_CHARACTERS), 1);
    }
}
