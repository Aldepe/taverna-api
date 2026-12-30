package io.github.aldepe.taverna.catalogue.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.platform.EmblemView;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.Background;
import io.github.aldepe.taverna.rulebook.Skill;
import io.github.aldepe.taverna.shared.EntryId;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@JsonInclude(Include.NON_NULL)
@Schema(description = "What a character was before")
public record BackgroundView(
        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Valid
        EmblemView emblem,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "The ones that it can raise. Empty for any of them")
        @NotNull
        @Size(max = 6)
        List<@NotNull Ability> abilities,

        @Schema(description = "Missing for any of the first ones")
        UUID feat,

        @Schema(description = "The option that is already decided in the feat, such as the list of a class")
        @Size(max = 80)
        String featOption,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 18)
        List<@NotNull Skill> skills,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 300)
        String tools,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 1000)
        String equipment,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 5)
        List<@NotNull @Valid KitView> kits,

        @Schema(description = "What else it gives, in the ones of the old rules") @Size(max = 10)
        List<@NotNull @Valid TraitView> features) {

    static BackgroundView of(Background it) {
        return new BackgroundView(
                EmblemView.of(it.emblem()),
                it.abilities(),
                it.feat().map(EntryId::value).orElse(null),
                it.featOption().isEmpty() ? null : it.featOption(),
                it.skills(),
                it.tools(),
                it.equipment(),
                KitView.of(it.kits()),
                it.traits().isEmpty() ? null : TraitView.of(it.traits()));
    }

    Background toBackground() {
        return new Background(
                emblem.toEmblem(),
                abilities,
                Optional.ofNullable(feat).map(EntryId::new),
                Objects.requireNonNullElse(featOption, ""),
                skills,
                tools,
                equipment,
                KitView.toKits(kits),
                TraitView.toTraits(features));
    }
}
