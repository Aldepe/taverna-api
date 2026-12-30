package io.github.aldepe.taverna.dice.infrastructure.live;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonSubTypes.Type;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import io.github.aldepe.taverna.dice.infrastructure.view.RollView;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

/** What happens with the dice, as the person who receives it can see it. */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
    @Type(value = RollMessage.RolledMessage.class, name = "ROLL"),
    @Type(value = RollMessage.RollSettledMessage.class, name = "ROLL_SETTLED")
})
sealed interface RollMessage {

    @Schema(description = "Somebody has rolled. It also comes to whoever has done it")
    record RolledMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) RollView roll) implements RollMessage {}

    @Schema(description = "Somebody has decided how much of the damage gets there")
    record RollSettledMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) RollView roll) implements RollMessage {}
}
