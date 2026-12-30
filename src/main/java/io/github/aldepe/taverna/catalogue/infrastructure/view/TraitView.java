package io.github.aldepe.taverna.catalogue.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.platform.ChangeView;
import io.github.aldepe.taverna.rulebook.Trait;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

@JsonInclude(Include.NON_NULL)
@Schema(description = "Something that a character has or can do from a level")
public record TraitView(
        @Schema(requiredMode = RequiredMode.REQUIRED, description = "It is not twice in the same entry")
        @NotNull
        @Size(max = 80)
        String key,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 120)
        String name,

        @Schema(requiredMode = RequiredMode.REQUIRED) int level,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "With a few marks of Markdown, and tables")
        @NotNull
        @Size(max = 8000)
        String text,

        @Size(max = 40) List<@NotNull @Valid ChangeView> changes,
        @Size(max = 10) List<@NotNull @Valid ChoiceView> choices) {

    static List<TraitView> of(List<Trait> traits) {
        return traits.stream()
                .map(trait -> new TraitView(
                        trait.key(),
                        trait.name(),
                        trait.level(),
                        trait.text(),
                        ChangeView.of(trait.changes()),
                        ChoiceView.of(trait.choices())))
                .toList();
    }

    static List<Trait> toTraits(List<TraitView> views) {
        return views == null
                ? List.of()
                : views.stream()
                        .map(view -> new Trait(
                                view.key(),
                                view.name(),
                                view.level(),
                                view.text(),
                                ChangeView.toChanges(view.changes()),
                                ChoiceView.toChoices(view.choices())))
                        .toList();
    }
}
