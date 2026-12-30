package io.github.aldepe.taverna.platform;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.rulebook.Armor;
import io.github.aldepe.taverna.rulebook.Armor.ArmorKind;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.Optional;

@JsonInclude(Include.NON_NULL)
@Schema(description = "Something to wear, or a shield")
public record ArmorView(
        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
        ArmorKind kind,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Of a shield, what it adds") @Min(0) @Max(40)
        int base,

        @Schema(description = "How much of the dexterity counts, when it is not all of it") @Min(0) @Max(10)
        Integer mostDexterity,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "The one that it needs, or 0") @Min(0) @Max(30)
        int strength,

        @Schema(requiredMode = RequiredMode.REQUIRED) boolean noisy) {

    public static ArmorView of(Armor armor) {
        return new ArmorView(
                armor.kind(), armor.base(), armor.mostDexterity().orElse(null), armor.strength(), armor.noisy());
    }

    public Armor toArmor() {
        return new Armor(kind, base, Optional.ofNullable(mostDexterity), strength, noisy);
    }
}
