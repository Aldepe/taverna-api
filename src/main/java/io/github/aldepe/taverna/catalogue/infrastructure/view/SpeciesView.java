package io.github.aldepe.taverna.catalogue.infrastructure.view;

import io.github.aldepe.taverna.platform.EmblemView;
import io.github.aldepe.taverna.rulebook.Species;
import io.github.aldepe.taverna.rulebook.Species.HeroSize;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

@Schema(description = "The people that a character comes from")
public record SpeciesView(
        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Valid
        EmblemView emblem,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 80)
        String creatureType,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "In words") @NotNull @Size(max = 300)
        String size,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotEmpty @Size(max = 2)
        List<@NotNull HeroSize> sizes,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "In metres")
        double speed,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 40)
        List<@NotNull @Valid TraitView> features) {

    static SpeciesView of(Species it) {
        return new SpeciesView(
                EmblemView.of(it.emblem()),
                it.creatureType(),
                it.size(),
                it.sizes(),
                it.speed(),
                TraitView.of(it.traits()));
    }

    Species toSpecies() {
        return new Species(emblem.toEmblem(), creatureType, size, sizes, speed, TraitView.toTraits(features));
    }
}
