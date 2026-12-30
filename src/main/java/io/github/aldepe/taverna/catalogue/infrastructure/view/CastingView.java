package io.github.aldepe.taverna.catalogue.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.Casting;
import io.github.aldepe.taverna.rulebook.Casting.Book;
import io.github.aldepe.taverna.rulebook.Casting.Kind;
import io.github.aldepe.taverna.rulebook.CharacterClass;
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
@Schema(description = "How somebody casts spells. In each list there is a number for each level")
public record CastingView(
        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
        Kind kind,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
        Ability ability,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "The class that has these spells in its list")
        @NotNull
        CharacterClass list,

        @Schema(description = "Missing when it does not have any") @Size(max = 20)
        List<@NotNull Integer> cantrips,

        @Size(max = 20) List<@NotNull Integer> prepared,

        @Schema(description = "In each level, how many slots there are of each level of spell") @Size(max = 20)
        List<@NotNull @Size(max = 9) List<@NotNull Integer>> slots,

        @Schema(description = "The spells that the document recommends to begin") @Size(max = 20)
        List<@NotNull UUID> suggested,

        @Schema(description = "Only for the ones who write their spells in a book") @Valid
        BookView book) {

    @Schema(description = "How many spells it has at the beginning, and how many more in each level")
    public record BookView(
            @Schema(requiredMode = RequiredMode.REQUIRED) int first,
            @Schema(requiredMode = RequiredMode.REQUIRED) int eachLevel) {}

    static CastingView of(Casting it) {
        return new CastingView(
                it.kind(),
                it.ability(),
                it.list(),
                it.cantrips().isEmpty() ? null : it.cantrips(),
                it.prepared().isEmpty() ? null : it.prepared(),
                it.slots().isEmpty() ? null : it.slots(),
                it.suggested().isEmpty()
                        ? null
                        : it.suggested().stream().map(EntryId::value).toList(),
                it.book()
                        .map(book -> new BookView(book.first(), book.eachLevel()))
                        .orElse(null));
    }

    Casting toCasting() {
        return new Casting(
                kind,
                ability,
                list,
                Objects.requireNonNullElse(cantrips, List.of()),
                Objects.requireNonNullElse(prepared, List.of()),
                Objects.requireNonNullElse(slots, List.of()),
                Objects.requireNonNullElse(suggested, List.<UUID>of()).stream()
                        .map(EntryId::new)
                        .toList(),
                Optional.ofNullable(book).map(it -> new Book(it.first(), it.eachLevel())));
    }
}
