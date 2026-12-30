package io.github.aldepe.taverna.catalogue.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.Casting;
import io.github.aldepe.taverna.rulebook.Casting.Kind;
import io.github.aldepe.taverna.shared.EntryId;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@JsonInclude(Include.NON_NULL)
@Schema(description = "How somebody casts spells. In each list there is a number for each level")
public record CastingView(
        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
        Kind kind,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
        Ability ability,

        @Schema(description = "Missing when it does not have any") @Size(max = 20)
        List<@NotNull Integer> cantrips,

        @Size(max = 20) List<@NotNull Integer> prepared,

        @Schema(description = "In each level, how many slots there are of each level of spell") @Size(max = 20)
        List<@NotNull @Size(max = 9) List<@NotNull Integer>> slots,

        @Schema(description = "The spells that the document recommends to begin") @Size(max = 20)
        List<@NotNull UUID> suggested) {

    static CastingView of(Casting it) {
        return new CastingView(
                it.kind(),
                it.ability(),
                it.cantrips().isEmpty() ? null : it.cantrips(),
                it.prepared().isEmpty() ? null : it.prepared(),
                it.slots().isEmpty() ? null : it.slots(),
                it.suggested().isEmpty()
                        ? null
                        : it.suggested().stream().map(EntryId::value).toList());
    }

    Casting toCasting() {
        return new Casting(
                kind,
                ability,
                Objects.requireNonNullElse(cantrips, List.of()),
                Objects.requireNonNullElse(prepared, List.of()),
                Objects.requireNonNullElse(slots, List.of()),
                Objects.requireNonNullElse(suggested, List.<UUID>of()).stream()
                        .map(EntryId::new)
                        .toList());
    }
}
