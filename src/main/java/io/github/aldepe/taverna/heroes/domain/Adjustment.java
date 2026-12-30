package io.github.aldepe.taverna.heroes.domain;

import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Texts;
import java.util.Objects;

/**
 * A number that somebody has corrected by hand, because of something that Taverna does not know. Either this is added to
 * it, or it is exactly this. In a score, a saving throw or a skill, it also says of which one.
 */
public record Adjustment(Figure figure, String of, double amount, boolean exact, String why) {

    private static final int MAX_WHY_LENGTH = 80;
    private static final int BIGGEST = 9999;

    /** What can be corrected. */
    public enum Figure {
        SCORE,
        SAVE,
        SKILL,
        ARMOR_CLASS,
        HIT_POINTS,
        INITIATIVE,
        SPEED,
        PROFICIENCY,
        PASSIVE_PERCEPTION,
        SPELL_ATTACK,
        SPELL_DIFFICULTY
    }

    public Adjustment {
        Objects.requireNonNull(figure, "figure");
        Objects.requireNonNull(of, "of");
        why = why.isBlank() ? "" : Texts.name(why, MAX_WHY_LENGTH, HeroProblem.TEXT_TOO_LONG);
        if (!(Math.abs(amount) <= BIGGEST)) {
            throw new RefusedException(HeroProblem.HERO_NOT_VALID);
        }
    }

    boolean isFor(Figure which, String ofWhich) {
        return figure == which && of.equals(ofWhich);
    }
}
