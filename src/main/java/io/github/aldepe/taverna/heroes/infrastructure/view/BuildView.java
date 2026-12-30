package io.github.aldepe.taverna.heroes.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.github.aldepe.taverna.heroes.domain.Adjustment;
import io.github.aldepe.taverna.heroes.domain.Adjustment.Figure;
import io.github.aldepe.taverna.heroes.domain.BiographyLine;
import io.github.aldepe.taverna.heroes.domain.Build;
import io.github.aldepe.taverna.heroes.domain.Build.ClassLevel;
import io.github.aldepe.taverna.heroes.domain.OwnTrait;
import io.github.aldepe.taverna.heroes.domain.Purse;
import io.github.aldepe.taverna.platform.ChangeView;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.shared.EntryId;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@JsonInclude(Include.NON_NULL)
@Schema(description = "Everything that a player has decided about their character. All the numbers come out of it")
public record BuildView(
        UUID species,
        UUID background,

        @Schema(
                requiredMode = RequiredMode.REQUIRED,
                description = "Before what the background and the feats add. The ones that are missing are 10")
        @NotNull
        @Size(max = 6)
        Map<@NotNull Ability, @NotNull Integer> scores,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "One by one, in their order")
        @NotNull
        @Size(max = 20)
        List<@NotNull @Valid ClassLevelView> levels,

        @Schema(
                requiredMode = RequiredMode.REQUIRED,
                description =
                        "By the path of each decision, as the sheet gives it. Something from the catalogue goes with"
                                + " its id")
        @NotNull
        @Size(max = 400)
        Map<@NotNull @Size(max = 600) String, @NotNull @Size(max = 80) List<@NotNull @Size(max = 120) String>> picks,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 400)
        List<@NotNull @Valid BelongingView> things,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Valid
        PurseView purse,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "What the player has written by themself")
        @NotNull
        @Size(max = 60)
        List<@NotNull @Valid OwnTraitView> traits,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "The numbers that somebody has corrected by hand")
        @NotNull
        @Size(max = 60)
        List<@NotNull @Valid AdjustmentView> adjustments,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Who they are. The empty lines are missing")
        @NotNull
        @Size(max = 20)
        Map<@NotNull BiographyLine, @NotNull @Size(max = 20000) String> biography) {

    @JsonInclude(Include.NON_NULL)
    public record ClassLevelView(
            @Schema(requiredMode = RequiredMode.REQUIRED) @JsonProperty("class") @NotNull
            UUID heroClass,

            @Schema(description = "What was rolled for its hit points. Missing for the usual ones")
            Integer die) {}

    @Schema(description = "In coins")
    public record PurseView(
            @Schema(requiredMode = RequiredMode.REQUIRED) int copper,
            @Schema(requiredMode = RequiredMode.REQUIRED) int silver,
            @Schema(requiredMode = RequiredMode.REQUIRED) int electrum,
            @Schema(requiredMode = RequiredMode.REQUIRED) int gold,
            @Schema(requiredMode = RequiredMode.REQUIRED) int platinum) {

        public static PurseView of(Purse purse) {
            return new PurseView(purse.copper(), purse.silver(), purse.electrum(), purse.gold(), purse.platinum());
        }

        public Purse toPurse() {
            return new Purse(copper, silver, electrum, gold, platinum);
        }
    }

    @JsonInclude(Include.NON_NULL)
    public record OwnTraitView(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID id,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 200)
            String name,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 10000)
            String text,

            @Size(max = 20) List<@NotNull @Valid ChangeView> changes) {

        static OwnTraitView of(OwnTrait trait) {
            return new OwnTraitView(
                    trait.id(),
                    trait.name(),
                    trait.text(),
                    trait.changes().isEmpty()
                            ? null
                            : trait.changes().stream().map(ChangeView::of).toList());
        }

        OwnTrait toTrait() {
            return new OwnTrait(id, name, text, ChangeView.toChanges(changes));
        }
    }

    @JsonInclude(Include.NON_NULL)
    public record AdjustmentView(
            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
            Figure figure,

            @Schema(description = "Which score, which saving throw or which skill. Missing for all of them")
            @Size(max = 40)
            String of,

            @Schema(requiredMode = RequiredMode.REQUIRED) double amount,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "It is exactly this, and it is not added")
            boolean exact,

            @Size(max = 200) String why) {

        static AdjustmentView of(Adjustment it) {
            return new AdjustmentView(
                    it.figure(),
                    it.of().isEmpty() ? null : it.of(),
                    it.amount(),
                    it.exact(),
                    it.why().isEmpty() ? null : it.why());
        }

        Adjustment toAdjustment() {
            return new Adjustment(
                    figure, Objects.requireNonNullElse(of, ""), amount, exact, Objects.requireNonNullElse(why, ""));
        }
    }

    public static BuildView of(Build build) {
        return new BuildView(
                build.species().map(EntryId::value).orElse(null),
                build.background().map(EntryId::value).orElse(null),
                build.scores(),
                build.levels().stream()
                        .map(it -> new ClassLevelView(
                                it.heroClass().value(), it.die().orElse(null)))
                        .toList(),
                build.picks(),
                build.things().stream().map(BelongingView::of).toList(),
                PurseView.of(build.purse()),
                build.traits().stream().map(OwnTraitView::of).toList(),
                build.adjustments().stream().map(AdjustmentView::of).toList(),
                build.biography());
    }

    public Build toBuild() {
        return new Build(
                Optional.ofNullable(species).map(EntryId::new),
                Optional.ofNullable(background).map(EntryId::new),
                scores,
                levels.stream()
                        .map(it -> new ClassLevel(new EntryId(it.heroClass()), Optional.ofNullable(it.die())))
                        .toList(),
                picks,
                things.stream().map(BelongingView::toBelonging).toList(),
                purse.toPurse(),
                traits.stream().map(OwnTraitView::toTrait).toList(),
                adjustments.stream().map(AdjustmentView::toAdjustment).toList(),
                biography);
    }
}
