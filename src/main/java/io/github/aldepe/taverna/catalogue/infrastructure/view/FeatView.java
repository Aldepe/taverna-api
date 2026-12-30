package io.github.aldepe.taverna.catalogue.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.platform.ChangeView;
import io.github.aldepe.taverna.platform.EmblemView;
import io.github.aldepe.taverna.rulebook.Feat;
import io.github.aldepe.taverna.rulebook.FeatCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

@JsonInclude(Include.NON_NULL)
public record FeatView(
        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Valid
        EmblemView emblem,

        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
        FeatCategory category,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "In words, or empty") @NotNull @Size(max = 300)
        String requirements,

        @Schema(requiredMode = RequiredMode.REQUIRED) boolean repeatable,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 8000)
        String text,

        @Size(max = 40) List<@NotNull @Valid ChangeView> changes,
        @Size(max = 10) List<@NotNull @Valid ChoiceView> choices) {

    static FeatView of(Feat it) {
        return new FeatView(
                EmblemView.of(it.emblem()),
                it.category(),
                it.requirements(),
                it.repeatable(),
                it.text(),
                ChangeView.of(it.changes()),
                ChoiceView.of(it.choices()));
    }

    Feat toFeat() {
        return new Feat(
                emblem.toEmblem(),
                category,
                requirements,
                repeatable,
                text,
                ChangeView.toChanges(changes),
                ChoiceView.toChoices(choices));
    }
}
