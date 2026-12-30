package io.github.aldepe.taverna.catalogue.domain;

import io.github.aldepe.taverna.shared.RefusedException;
import java.util.Map;
import java.util.regex.Pattern;

/** How dangerous a monster is. The weakest ones have a fraction, and it is written like that. */
public record Challenge(String text) {

    private static final Map<String, Double> FRACTIONS = Map.of("1/8", 0.125, "1/4", 0.25, "1/2", 0.5);
    private static final Pattern WHOLE = Pattern.compile("\\d|[12]\\d|30");

    public Challenge {
        if (!FRACTIONS.containsKey(text) && !WHOLE.matcher(text).matches()) {
            throw new RefusedException(CatalogueProblem.MONSTER_NOT_VALID);
        }
    }

    public double value() {
        var fraction = FRACTIONS.get(text);
        return fraction == null ? Integer.parseInt(text) : fraction;
    }
}
