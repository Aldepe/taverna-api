package io.github.aldepe.taverna.catalogue.infrastructure.view;

import io.github.aldepe.taverna.catalogue.domain.CharacterClass;
import io.github.aldepe.taverna.catalogue.domain.Spell;
import io.github.aldepe.taverna.catalogue.domain.SpellSchool;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.List;

@Schema(description = "A spell. A cantrip is of level 0")
public record SpellView(
        @Schema(requiredMode = RequiredMode.REQUIRED) int level,

        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
        SpellSchool school,

        @Schema(requiredMode = RequiredMode.REQUIRED) List<CharacterClass> classes,
        @Schema(requiredMode = RequiredMode.REQUIRED) String castingTime,
        @Schema(requiredMode = RequiredMode.REQUIRED) String range,
        @Schema(requiredMode = RequiredMode.REQUIRED) String components,
        @Schema(requiredMode = RequiredMode.REQUIRED) String duration,
        @Schema(requiredMode = RequiredMode.REQUIRED) boolean ritual,
        @Schema(requiredMode = RequiredMode.REQUIRED) boolean concentration,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "With a few marks of Markdown, and tables")
        String text) {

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
                spell.text());
    }

    public Spell toSpell() {
        return new Spell(level, school, classes, castingTime, range, components, duration, ritual, concentration, text);
    }
}
