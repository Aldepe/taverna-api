package io.github.aldepe.taverna.encounters.infrastructure.live;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonSubTypes.Type;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import io.github.aldepe.taverna.encounters.infrastructure.view.EncounterView;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

/** What happens while an encounter is prepared. Only the DM gets it. */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({@Type(value = EncounterMessage.EncounterChangedMessage.class, name = "ENCOUNTER")})
sealed interface EncounterMessage {

    @Schema(description = "Something is different in an encounter. It comes whole, and the last one is the good one")
    record EncounterChangedMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) EncounterView encounter) implements EncounterMessage {}
}
