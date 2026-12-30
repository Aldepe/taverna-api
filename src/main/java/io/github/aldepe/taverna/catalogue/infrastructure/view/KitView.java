package io.github.aldepe.taverna.catalogue.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.rulebook.Kit;
import io.github.aldepe.taverna.shared.EntryId;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Schema(description = "What somebody can begin with: some things and some gold")
public record KitView(
        @Schema(requiredMode = RequiredMode.REQUIRED) int gold,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 40)
        List<@NotNull @Valid ThingView> things) {

    @JsonInclude(Include.NON_NULL)
    public record ThingView(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID thing,

            @Schema(requiredMode = RequiredMode.REQUIRED) int count,

            @Schema(description = "When it is one in particular") @Size(max = 120)
            String name) {}

    static List<KitView> of(List<Kit> kits) {
        return kits.stream()
                .map(kit -> new KitView(
                        kit.gold(),
                        kit.things().stream()
                                .map(it -> new ThingView(
                                        it.thing().value(),
                                        it.count(),
                                        it.name().isEmpty() ? null : it.name()))
                                .toList()))
                .toList();
    }

    static List<Kit> toKits(List<KitView> views) {
        return views == null
                ? List.of()
                : views.stream()
                        .map(view -> new Kit(
                                view.gold(),
                                view.things().stream()
                                        .map(it -> new Kit.Thing(
                                                new EntryId(it.thing()),
                                                it.count(),
                                                Objects.requireNonNullElse(it.name(), "")))
                                        .toList()))
                        .toList();
    }
}
