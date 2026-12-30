package io.github.aldepe.taverna.heroes.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.heroes.domain.DeathSaves;
import io.github.aldepe.taverna.heroes.domain.Play;
import io.github.aldepe.taverna.heroes.domain.Play.Concentration;
import io.github.aldepe.taverna.heroes.domain.Play.Form;
import io.github.aldepe.taverna.platform.EmblemView;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.ImageId;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@JsonInclude(Include.NON_NULL)
@Schema(description = "What a character has spent since the last rest. What is not here is whole")
public record PlayView(
        @Schema(requiredMode = RequiredMode.REQUIRED, description = "By the key of each resource")
        Map<String, Integer> used,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "By the level of the spells")
        Map<Integer, Integer> slots,

        @Schema(requiredMode = RequiredMode.REQUIRED) int pactSlots,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "By their sides")
        Map<Integer, Integer> hitDice,

        @Schema(requiredMode = RequiredMode.REQUIRED) DeathSavesView deathSaves,
        @Schema(requiredMode = RequiredMode.REQUIRED) boolean inspired,
        ConcentrationView concentration,

        @Schema(description = "The animal that they have turned into")
        FormView form) {

    public record DeathSavesView(
            @Schema(requiredMode = RequiredMode.REQUIRED) @Min(0) @Max(3)
            int successes,

            @Schema(requiredMode = RequiredMode.REQUIRED) @Min(0) @Max(3)
            int failures) {

        static DeathSavesView of(DeathSaves saves) {
            return new DeathSavesView(saves.successes(), saves.failures());
        }

        public DeathSaves toSaves() {
            return new DeathSaves(successes, failures);
        }
    }

    @JsonInclude(Include.NON_NULL)
    public record ConcentrationView(
            UUID spell,

            @Schema(requiredMode = RequiredMode.REQUIRED) @Size(max = 120)
            String name) {

        static ConcentrationView of(Concentration it) {
            return new ConcentrationView(it.spell().map(EntryId::value).orElse(null), it.name());
        }

        public Concentration toConcentration() {
            return new Concentration(Optional.ofNullable(spell).map(EntryId::new), name);
        }
    }

    @JsonInclude(Include.NON_NULL)
    @Schema(description = "The rest is how they looked before")
    public record FormView(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID beast,
            UUID image,
            EmblemView emblem,
            @Schema(requiredMode = RequiredMode.REQUIRED) double size) {

        static FormView of(Form form) {
            return new FormView(
                    form.beast().value(),
                    form.image().map(ImageId::value).orElse(null),
                    form.emblem().map(EmblemView::of).orElse(null),
                    form.size());
        }

        Form toForm() {
            return new Form(
                    new EntryId(beast),
                    Optional.ofNullable(image).map(ImageId::new),
                    Optional.ofNullable(emblem).map(EmblemView::toEmblem),
                    size);
        }
    }

    public static PlayView of(Play play) {
        return new PlayView(
                play.used(),
                play.slots(),
                play.pactSlots(),
                play.hitDice(),
                DeathSavesView.of(play.deathSaves()),
                play.inspired(),
                play.concentration().map(ConcentrationView::of).orElse(null),
                play.form().map(FormView::of).orElse(null));
    }

    public Play toPlay() {
        return new Play(
                used,
                slots,
                pactSlots,
                hitDice,
                deathSaves.toSaves(),
                inspired,
                Optional.ofNullable(concentration).map(ConcentrationView::toConcentration),
                Optional.ofNullable(form).map(FormView::toForm));
    }
}
