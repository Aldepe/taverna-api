package io.github.aldepe.taverna.tabletop.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.tabletop.domain.HealthShown;
import io.github.aldepe.taverna.tabletop.domain.SeenCreature;
import io.github.aldepe.taverna.tabletop.domain.Stats;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Optional;

@JsonInclude(Include.NON_NULL)
@Schema(description = "Only for the DM and for whoever plays with it")
public record SheetView(
        @Schema(requiredMode = RequiredMode.REQUIRED, description = "To send back when its look or its numbers change")
        int version,

        Integer armorClass,
        @Schema(requiredMode = RequiredMode.REQUIRED) int initiativeBonus,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "A text, because some also fly or swim")
        @NotNull
        @Size(max = 200)
        String speed,

        @Schema(description = "How many metres it sees without any light. Missing when it sees nothing")
        Double darkvision,

        @Schema(description = "Only for the DM") @Valid SecretsView secrets) {

    @JsonInclude(Include.NON_NULL)
    public record SecretsView(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 8000)
            String notes,

            @Schema(enumAsRef = true, description = "Missing when its health is shown as the table says")
            HealthShown shown,

            @Schema(description = "Missing when it is not from the catalogue") @Valid
            NatureView nature) {}

    static SheetView of(SeenCreature.Sheet sheet) {
        return new SheetView(
                sheet.version(),
                sheet.stats().armorClass().orElse(null),
                sheet.stats().initiativeBonus(),
                sheet.stats().speed(),
                Optional.of(sheet.stats().darkvision())
                        .filter(metres -> metres > 0)
                        .orElse(null),
                sheet.secrets()
                        .map(secrets -> new SecretsView(
                                secrets.notes(),
                                secrets.shown().orElse(null),
                                secrets.nature().map(NatureView::of).orElse(null)))
                        .orElse(null));
    }

    Stats toStats() {
        return new Stats(
                Optional.ofNullable(armorClass),
                initiativeBonus,
                speed,
                Optional.ofNullable(darkvision).orElse(0.0));
    }
}
