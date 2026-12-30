package io.github.aldepe.taverna.platform;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.rulebook.Weapon;
import io.github.aldepe.taverna.rulebook.Weapon.Property;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@JsonInclude(Include.NON_NULL)
@Schema(description = "Something to attack with")
public record WeaponView(
        @Schema(requiredMode = RequiredMode.REQUIRED) boolean martial,
        @Schema(requiredMode = RequiredMode.REQUIRED) boolean ranged,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Some dice, or only a number")
        @NotNull
        @Pattern(regexp = WeaponView.DICE)
        String damage,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "In words") @NotNull @Size(max = 40)
        String type,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 9)
        List<@NotNull Property> properties,

        @Schema(description = "What it does with two hands, when it is more") @Pattern(regexp = WeaponView.DICE)
        String withTwoHands,

        @Schema(description = "In metres, such as 24/96") @Size(max = 20)
        String range,

        @Size(max = 40) String mastery) {

    static final String DICE = "\\d{1,3}(d\\d{1,3})?";

    public static WeaponView of(Weapon weapon) {
        return new WeaponView(
                weapon.martial(),
                weapon.ranged(),
                weapon.damage(),
                weapon.type(),
                weapon.properties().stream().sorted().toList(),
                weapon.withTwoHands().isEmpty() ? null : weapon.withTwoHands(),
                weapon.range().isEmpty() ? null : weapon.range(),
                weapon.mastery().isEmpty() ? null : weapon.mastery());
    }

    public Weapon toWeapon() {
        return new Weapon(
                martial,
                ranged,
                damage,
                type,
                Set.copyOf(properties),
                Objects.requireNonNullElse(withTwoHands, ""),
                Objects.requireNonNullElse(range, ""),
                Objects.requireNonNullElse(mastery, ""));
    }
}
