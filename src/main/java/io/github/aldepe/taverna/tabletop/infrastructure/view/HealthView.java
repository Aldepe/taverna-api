package io.github.aldepe.taverna.tabletop.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonSubTypes.Type;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.tabletop.domain.Health;
import io.github.aldepe.taverna.tabletop.domain.HealthSeen;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import io.github.aldepe.taverna.tabletop.domain.Wounds;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

/** As much of the health as somebody can know. */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
    @Type(value = HealthView.NumbersView.class, name = "NUMBERS"),
    @Type(value = HealthView.BarView.class, name = "BAR"),
    @Type(value = HealthView.WordView.class, name = "WORD")
})
public sealed interface HealthView {

    static HealthView of(HealthSeen seen) {
        return switch (seen) {
            case HealthSeen.Numbers(var health) -> new NumbersView(health.max(), health.current(), health.temporary());
            case HealthSeen.Bar(var part) -> new BarView(part);
            case HealthSeen.Word(var wounds) -> new WordView(wounds);
        };
    }

    /** Only the numbers are enough to write it down. */
    default Health toHealth() {
        throw new RefusedException(TabletopProblem.HEALTH_NOT_VALID);
    }

    record NumbersView(
            @Schema(requiredMode = RequiredMode.REQUIRED) int max,
            @Schema(requiredMode = RequiredMode.REQUIRED) int current,
            @Schema(requiredMode = RequiredMode.REQUIRED) int temporary)
            implements HealthView {

        @Override
        public Health toHealth() {
            return new Health(max, current, temporary);
        }
    }

    record BarView(
            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    description = "How much is left, from 0 to 100, in steps of 5")
            int part)
            implements HealthView {}

    record WordView(
            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
            Wounds wounds) implements HealthView {}
}
