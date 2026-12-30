package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.Emblem;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Texts;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * What everybody can tell about a creature by looking at it. The size is how many squares it takes up on each side. On its
 * medal there is its image, or else its emblem, or else the letter of its name.
 */
public record Look(
        String name, Optional<ImageId> image, Optional<Emblem> emblem, double size, Optional<AccountId> owner) {

    public static final int MAX_NAME_LENGTH = 40;
    public static final int MAX_SIZE = 10;

    private static final double TINY = 0.5;
    private static final Pattern NUMBER_AT_THE_END = Pattern.compile("\\s+\\d+$");

    public Look {
        Objects.requireNonNull(image, "image");
        Objects.requireNonNull(emblem, "emblem");
        Objects.requireNonNull(owner, "owner");
        name = Texts.name(name, MAX_NAME_LENGTH, TabletopProblem.TOKEN_NOT_VALID);
        if (size != TINY && !(size >= 1 && size <= MAX_SIZE && size == Math.rint(size))) {
            throw new RefusedException(TabletopProblem.TOKEN_NOT_VALID);
        }
    }

    public Look(String name, Optional<ImageId> image, double size, Optional<AccountId> owner) {
        this(name, image, Optional.empty(), size, owner);
    }

    public Look withoutOwner() {
        return new Look(name, image, emblem, size, Optional.empty());
    }

    /** "Goblin 1" and "Goblin 2" are both a goblin. */
    public String kind() {
        return NUMBER_AT_THE_END.matcher(name).replaceFirst("");
    }
}
