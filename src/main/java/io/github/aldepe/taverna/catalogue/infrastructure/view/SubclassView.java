package io.github.aldepe.taverna.catalogue.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.github.aldepe.taverna.rulebook.Subclass;
import io.github.aldepe.taverna.shared.EntryId;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@JsonInclude(Include.NON_NULL)
@Schema(description = "One of the ways of being of a class")
public record SubclassView(
        @Schema(requiredMode = RequiredMode.REQUIRED) @JsonProperty("class") @NotNull
        UUID ofClass,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 8000)
        String text,

        @Schema(description = "When it is the subclass that knows how to cast spells") @Valid
        CastingView casting,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 40)
        List<@NotNull @Valid TraitView> features) {

    static SubclassView of(Subclass it) {
        return new SubclassView(
                it.ofClass().value(),
                it.text(),
                it.casting().map(CastingView::of).orElse(null),
                TraitView.of(it.traits()));
    }

    Subclass toSubclass() {
        return new Subclass(
                new EntryId(ofClass),
                text,
                Optional.ofNullable(casting).map(CastingView::toCasting),
                TraitView.toTraits(features));
    }
}
