package io.github.aldepe.taverna.tabletop.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.tabletop.domain.SeenCombat;
import io.github.aldepe.taverna.tabletop.domain.TokenId;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.List;
import java.util.UUID;

@JsonInclude(Include.NON_NULL)
public record CombatView(
        @Schema(requiredMode = RequiredMode.REQUIRED, description = "0 while everybody writes their initiative down")
        int round,

        @Schema(description = "The token that has the turn. Missing before the first one, or when it is out of sight")
        UUID playing,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "In the order in which they play")
        List<FighterView> fighters) {

    @JsonInclude(Include.NON_NULL)
    public record FighterView(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID token,

            @Schema(description = "Missing until it is written down, and until then it has no turns")
            Integer initiative) {}

    public static CombatView of(SeenCombat combat) {
        return new CombatView(
                combat.round(),
                combat.playing().map(TokenId::value).orElse(null),
                combat.fighters().stream()
                        .map(fighter -> new FighterView(
                                fighter.token().value(), fighter.initiative().orElse(null)))
                        .toList());
    }
}
