package io.github.aldepe.taverna.tabletop.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.tabletop.domain.Condition;
import io.github.aldepe.taverna.tabletop.domain.State;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotNull;
import java.util.Optional;

@JsonInclude(Include.NON_NULL)
public record StateView(
        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
        Condition condition,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Always 1, except in the exhaustion")
        int level,

        @Schema(description = "It ends by itself with the turn of this creature in that round")
        Integer lastRound) {

    static StateView of(State state) {
        return new StateView(state.condition(), state.level(), state.lastRound().orElse(null));
    }

    State toState() {
        return new State(condition, level, Optional.ofNullable(lastRound));
    }
}
