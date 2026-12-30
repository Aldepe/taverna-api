package io.github.aldepe.taverna.platform;

import io.github.aldepe.taverna.shared.Emblem;
import io.github.aldepe.taverna.shared.Enamel;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** The same in the contract of every module that has medals. */
@Schema(description = "A medal without an image: one of the drawings that the web has, on a colour")
public record EmblemView(
        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Pattern(regexp = "[a-z0-9-]{1,40}")
        String drawing,

        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
        Enamel enamel) {

    public static EmblemView of(Emblem emblem) {
        return new EmblemView(emblem.drawing(), emblem.enamel());
    }

    public Emblem toEmblem() {
        return new Emblem(drawing, enamel);
    }
}
