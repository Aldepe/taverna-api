package io.github.aldepe.taverna.tabletop.infrastructure.view;

import io.github.aldepe.taverna.tabletop.domain.HealthRules;
import io.github.aldepe.taverna.tabletop.domain.HealthShown;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotNull;

@Schema(description = "How much the players see of the health of the others")
public record HealthRulesView(
        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
        HealthShown enemies,

        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
        HealthShown companions) {

    public static HealthRulesView of(HealthRules rules) {
        return new HealthRulesView(rules.enemies(), rules.companions());
    }

    public HealthRules toRules() {
        return new HealthRules(enemies, companions);
    }
}
