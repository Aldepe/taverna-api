package io.github.aldepe.taverna.heroes.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.heroes.domain.Belonging;
import io.github.aldepe.taverna.platform.ArmorView;
import io.github.aldepe.taverna.platform.WeaponView;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.shared.EntryId;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@JsonInclude(Include.NON_NULL)
@Schema(description = "Something that a character has")
public record BelongingView(
        @Schema(requiredMode = RequiredMode.REQUIRED, description = "The web chooses it") @NotNull
        UUID id,

        @Schema(description = "What it is in the catalogue. Missing when somebody has made it up")
        UUID entry,

        @Schema(description = "Which weapon or which armour it is, when the entry is only its magic")
        UUID base,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 200)
        String name,

        @Schema(requiredMode = RequiredMode.REQUIRED) int count,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "They have it on, or in their hands")
        boolean inUse,

        @Schema(requiredMode = RequiredMode.REQUIRED) boolean attuned,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "To the attack and to the damage, or to the armour")
        int bonus,

        @Schema(description = "With which ability they attack, when it is not the usual one")
        Ability ability,

        @Schema(description = "In kilos, when it is not the one of the catalogue")
        Double weight,

        @Schema(description = "Only for one that somebody has made up") @Valid
        WeaponView weapon,

        @Schema(description = "Only for one that somebody has made up") @Valid
        ArmorView armor,

        @Size(max = 4000) String notes) {

    public static BelongingView of(Belonging thing) {
        return new BelongingView(
                thing.id(),
                thing.entry().map(EntryId::value).orElse(null),
                thing.base().map(EntryId::value).orElse(null),
                thing.name(),
                thing.count(),
                thing.inUse(),
                thing.attuned(),
                thing.bonus(),
                thing.ability().orElse(null),
                thing.weight().orElse(null),
                thing.weapon().map(WeaponView::of).orElse(null),
                thing.armor().map(ArmorView::of).orElse(null),
                thing.notes().isEmpty() ? null : thing.notes());
    }

    public Belonging toBelonging() {
        return new Belonging(
                id,
                Optional.ofNullable(entry).map(EntryId::new),
                Optional.ofNullable(base).map(EntryId::new),
                name,
                count,
                inUse,
                attuned,
                bonus,
                Optional.ofNullable(ability),
                Optional.ofNullable(weight),
                Optional.ofNullable(weapon).map(WeaponView::toWeapon),
                Optional.ofNullable(armor).map(ArmorView::toArmor),
                Objects.requireNonNullElse(notes, ""));
    }
}
