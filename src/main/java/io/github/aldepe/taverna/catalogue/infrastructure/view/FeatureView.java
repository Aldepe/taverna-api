package io.github.aldepe.taverna.catalogue.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.catalogue.domain.Feature;
import io.github.aldepe.taverna.catalogue.domain.Uses;
import io.github.aldepe.taverna.catalogue.domain.UsesPer;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Optional;

@JsonInclude(Include.NON_NULL)
@Schema(description = "Something that a monster is or can do")
public record FeatureView(
        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 200)
        String name,

        @Schema(description = "Missing when it can be used all the time") @Valid
        UsesView uses,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "With a few marks of Markdown")
        @NotNull
        @Size(max = 8000)
        String text) {

    @JsonInclude(Include.NON_NULL)
    @Schema(description = "How many times it can be used, and when it comes back")
    public record UsesView(
            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
            UsesPer per,

            @Schema(requiredMode = RequiredMode.REQUIRED) int times,

            @Schema(description = "When in its own lair it can do it more times")
            Integer timesInLair,

            @Schema(description = "It comes back when a die of six gives this number or more")
            Integer from) {

        static UsesView of(Uses uses) {
            return new UsesView(
                    uses.per(),
                    uses.times(),
                    uses.timesInLair().orElse(null),
                    uses.from().orElse(null));
        }

        Uses toUses() {
            return new Uses(per, times, Optional.ofNullable(timesInLair), Optional.ofNullable(from));
        }
    }

    static List<FeatureView> of(List<Feature> features) {
        return features.stream()
                .map(feature -> new FeatureView(
                        feature.name(), feature.uses().map(UsesView::of).orElse(null), feature.text()))
                .toList();
    }

    static List<Feature> toFeatures(List<FeatureView> views) {
        return views.stream()
                .map(view -> new Feature(
                        view.name(), Optional.ofNullable(view.uses()).map(UsesView::toUses), view.text()))
                .toList();
    }
}
