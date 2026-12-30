package io.github.aldepe.taverna.tabletop.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.Power;
import io.github.aldepe.taverna.shared.Power.Comeback;
import io.github.aldepe.taverna.shared.Power.What;
import io.github.aldepe.taverna.tabletop.domain.Nature;
import io.github.aldepe.taverna.tabletop.domain.Spent;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Schema(description = "Which monster of the catalogue a creature is, and what it has left. Only for the DM")
public record NatureView(
        @Schema(
                requiredMode = RequiredMode.REQUIRED,
                description = "Its sheet is in the catalogue, if nobody deleted it")
        @NotNull
        UUID monster,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "What it can only do a few times")
        @NotNull
        @Size(max = Nature.MOST_POWERS)
        List<@NotNull @Valid PowerView> powers) {

    @JsonInclude(Include.NON_NULL)
    public record PowerView(
            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true, name = "what") @NotNull
            What what,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Empty when it does not have one of its own")
            @NotNull
            @Size(max = 120)
            String name,

            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
            Comeback comeback,

            @Schema(requiredMode = RequiredMode.REQUIRED) int times,

            @Schema(description = "It comes back when a die of six gives this number or more")
            Integer from,

            @Schema(requiredMode = RequiredMode.REQUIRED) int used,

            @Schema(description = "The die that the server has just rolled for it")
            Integer rolled) {

        static PowerView of(Spent spent) {
            var power = spent.power();
            return new PowerView(
                    power.what(),
                    power.name(),
                    power.comeback(),
                    power.times(),
                    power.from().orElse(null),
                    spent.used(),
                    spent.rolled().orElse(null));
        }

        Spent toSpent() {
            return new Spent(
                    new Power(what, name, comeback, times, Optional.ofNullable(from)),
                    used,
                    Optional.ofNullable(rolled));
        }
    }

    static NatureView of(Nature nature) {
        return new NatureView(
                nature.monster().value(),
                nature.powers().stream().map(PowerView::of).toList());
    }

    Nature toNature() {
        return new Nature(
                new EntryId(monster), powers.stream().map(PowerView::toSpent).toList());
    }
}
