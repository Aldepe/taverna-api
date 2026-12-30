package io.github.aldepe.taverna.catalogue.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.platform.AmountView;
import io.github.aldepe.taverna.platform.ChangeView;
import io.github.aldepe.taverna.rulebook.CharacterClass;
import io.github.aldepe.taverna.rulebook.Choice;
import io.github.aldepe.taverna.rulebook.Choice.Of;
import io.github.aldepe.taverna.rulebook.Choice.SpellRange;
import io.github.aldepe.taverna.rulebook.FeatCategory;
import io.github.aldepe.taverna.rulebook.Free;
import io.github.aldepe.taverna.rulebook.Option;
import io.github.aldepe.taverna.rulebook.Rest;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@JsonInclude(Include.NON_NULL)
@Schema(description = "Something to decide about a feature. What there is to choose from is only a suggestion")
public record ChoiceView(
        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 80)
        String key,

        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
        Of of,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "How many of them") @NotNull @Valid
        AmountView amount,

        @Schema(description = "From this level. Missing when it is from the beginning")
        Integer level,

        @Schema(description = "The ones to choose from. When it is missing, any of them") @Size(max = 40)
        List<@NotNull @Size(max = 80) String> which,

        @Schema(description = "The skills are the ones of the class")
        Boolean fromTheClass,

        @Schema(enumAsRef = true, description = "FEAT: of which kind")
        FeatCategory category,

        @Schema(description = "SPELL: of which classes. When it is empty, of any") @Size(max = 8)
        List<@NotNull CharacterClass> lists,

        @Schema(description = "SPELL: the lowest level, where 0 is a cantrip")
        Integer from,

        Integer to,
        Boolean ritual,

        @Schema(description = "SPELL: what can be done with them without a slot") @Valid
        FreeView free,

        @Schema(description = "BEAST: the most challenging that it can be") @Valid
        AmountView upTo,

        @Schema(description = "INCREASE: the highest that a score can get to")
        Integer most,

        @Size(max = 60) List<@NotNull @Valid OptionView> options) {

    private static final int HIGHEST_SPELL = 9;

    @JsonInclude(Include.NON_NULL)
    public record FreeView(@Valid AmountView amount, Rest comeback, Boolean atWill) {

        static FreeView of(Free free) {
            return free.isAtWill()
                    ? new FreeView(null, null, true)
                    : new FreeView(AmountView.of(free.amount().orElseThrow()), free.comeback(), null);
        }

        Free toFree() {
            return Boolean.TRUE.equals(atWill) || amount == null
                    ? Free.AT_WILL
                    : new Free(Optional.of(amount.toAmount()), Objects.requireNonNullElse(comeback, Rest.LONG));
        }
    }

    @JsonInclude(Include.NON_NULL)
    public record OptionView(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 80)
            String key,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 120)
            String name,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 8000)
            String text,

            @Size(max = 40) List<@NotNull @Valid ChangeView> changes,
            @Size(max = 10) List<@NotNull @Valid ChoiceView> choices) {

        static OptionView of(Option option) {
            return new OptionView(
                    option.key(),
                    option.name(),
                    option.text(),
                    ChangeView.of(option.changes()),
                    ChoiceView.of(option.choices()));
        }

        Option toOption() {
            return new Option(key, name, text, ChangeView.toChanges(changes), ChoiceView.toChoices(choices));
        }
    }

    static List<ChoiceView> of(List<Choice> choices) {
        return choices.isEmpty() ? null : choices.stream().map(ChoiceView::of).toList();
    }

    static ChoiceView of(Choice choice) {
        var spells = choice.spells();
        return new ChoiceView(
                choice.key(),
                choice.of(),
                AmountView.of(choice.amount()),
                choice.level() > 1 ? choice.level() : null,
                choice.which().isEmpty() ? null : choice.which(),
                choice.fromTheClass() ? true : null,
                choice.category().orElse(null),
                spells.map(SpellRange::lists).orElse(null),
                spells.map(SpellRange::from).orElse(null),
                spells.map(SpellRange::to).orElse(null),
                spells.filter(SpellRange::ritual).map(it -> true).orElse(null),
                spells.flatMap(SpellRange::free).map(FreeView::of).orElse(null),
                choice.upTo().map(AmountView::of).orElse(null),
                choice.of() == Of.INCREASE ? choice.most() : null,
                choice.options().isEmpty()
                        ? null
                        : choice.options().stream().map(OptionView::of).toList());
    }

    static List<Choice> toChoices(List<ChoiceView> views) {
        return views == null
                ? List.of()
                : views.stream().map(ChoiceView::toChoice).toList();
    }

    Choice toChoice() {
        return new Choice(
                key,
                of,
                amount.toAmount(),
                Objects.requireNonNullElse(level, 1),
                Objects.requireNonNullElse(which, List.of()),
                Boolean.TRUE.equals(fromTheClass),
                Optional.ofNullable(category),
                of == Of.SPELL
                        ? Optional.of(new SpellRange(
                                Objects.requireNonNullElse(lists, List.of()),
                                Objects.requireNonNullElse(from, 0),
                                Objects.requireNonNullElse(to, HIGHEST_SPELL),
                                Boolean.TRUE.equals(ritual),
                                Optional.ofNullable(free).map(FreeView::toFree)))
                        : Optional.empty(),
                Optional.ofNullable(upTo).map(AmountView::toAmount),
                Objects.requireNonNullElse(most, Choice.USUAL_MOST),
                options == null
                        ? List.of()
                        : options.stream().map(OptionView::toOption).toList());
    }
}
