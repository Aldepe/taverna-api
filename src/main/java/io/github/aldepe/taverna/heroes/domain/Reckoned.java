package io.github.aldepe.taverna.heroes.domain;

import java.util.List;
import java.util.Objects;

/** A number of the sheet, with everything that it comes from. */
public record Reckoned(double total, List<Share> shares) {

    public enum ShareOf {
        /** The number that everybody begins with. */
        BASE,
        ABILITY,
        PROFICIENCY,
        /** The levels of a class. */
        CLASS,
        THING,
        TRAIT,
        EXHAUSTION,
        /** The animal that they have turned into. */
        BEAST,
        BY_HAND
    }

    /** The name is the one of the ability, of the thing or of the feature, or what somebody has written. */
    public record Share(ShareOf of, String name, double amount) {

        public Share {
            Objects.requireNonNull(of, "of");
            Objects.requireNonNull(name, "name");
        }
    }

    public Reckoned {
        shares = List.copyOf(shares);
    }

    static Reckoned of(List<Share> shares) {
        return new Reckoned(
                shares.stream().mapToDouble(Share::amount).sum(),
                shares.stream()
                        .filter(share -> share.amount() != 0 || share.of() == ShareOf.BASE)
                        .toList());
    }

    public int whole() {
        return (int) total;
    }
}
