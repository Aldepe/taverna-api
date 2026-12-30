package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.TokenId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * A combat, as somebody gets to know it. Until the first turn that they see, the round is 0. After that, if nobody is
 * playing, it is because they have lost sight of whoever was.
 */
public record SeenCombat(int round, Optional<TokenId> playing, List<SeenFighter> fighters) {

    public SeenCombat {
        Objects.requireNonNull(playing, "playing");
        fighters = List.copyOf(fighters);
    }

    public record SeenFighter(TokenId token, Optional<Integer> initiative) {}
}
