package io.github.aldepe.taverna.catalogue.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.catalogue.domain.Spell;
import io.github.aldepe.taverna.catalogue.domain.SpellSchool;
import io.github.aldepe.taverna.rulebook.CharacterClass;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Optional;

@JsonInclude(Include.NON_NULL)
@Schema(description = "A spell. A cantrip is of level 0")
public record SpellView(
        @Schema(requiredMode = RequiredMode.REQUIRED) @Min(0) @Max(9)
        int level,

        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
        SpellSchool school,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 8)
        List<@NotNull CharacterClass> classes,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 300)
        String castingTime,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 200)
        String range,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 500)
        String components,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 200)
        String duration,

        @Schema(requiredMode = RequiredMode.REQUIRED) boolean ritual,
        @Schema(requiredMode = RequiredMode.REQUIRED) boolean concentration,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "With a few marks of Markdown, and tables")
        @NotNull
        @Size(max = 12000)
        String text,

        @Schema(description = "What is rolled for it. Missing when there is nothing to roll") @Valid
        SpellDeedView deed) {

    public static SpellView of(Spell spell) {
        return new SpellView(
                spell.level(),
                spell.school(),
                spell.classes(),
                spell.castingTime(),
                spell.range(),
                spell.components(),
                spell.duration(),
                spell.ritual(),
                spell.concentration(),
                spell.text(),
                spell.deed().map(SpellDeedView::of).orElse(null));
    }

    public Spell toSpell() {
        return new Spell(
                level,
                school,
                classes,
                castingTime,
                range,
                components,
                duration,
                ritual,
                concentration,
                text,
                Optional.ofNullable(deed).map(SpellDeedView::toDeed));
    }
}
