package io.github.aldepe.taverna.catalogue.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.platform.EmblemView;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.HeroClass;
import io.github.aldepe.taverna.rulebook.HeroClass.Later;
import io.github.aldepe.taverna.rulebook.HeroClass.SkillChoice;
import io.github.aldepe.taverna.rulebook.Skill;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@JsonInclude(Include.NON_NULL)
@Schema(description = "A class, with everything that it gives in its twenty levels")
public record HeroClassView(
        @Schema(requiredMode = RequiredMode.REQUIRED) EmblemView emblem,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "What whoever chooses it usually likes")
        String likes,

        @Schema(requiredMode = RequiredMode.REQUIRED) String complexity,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "The sides of the die of its hit points")
        int die,

        @Schema(requiredMode = RequiredMode.REQUIRED) List<Ability> primary,
        @Schema(requiredMode = RequiredMode.REQUIRED) List<Ability> saves,
        @Schema(requiredMode = RequiredMode.REQUIRED) SkillChoiceView skills,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Kinds of weapons, such as SIMPLE and MARTIAL")
        List<String> weapons,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "LIGHT, MEDIUM, HEAVY and SHIELD")
        List<String> armor,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "In words, or empty")
        String tools,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "What the document says about how it begins")
        String equipment,

        @Schema(requiredMode = RequiredMode.REQUIRED) List<KitView> kits,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "What it gives when it is not the first class")
        LaterView multiclass,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "The six scores that suit it")
        List<Integer> scores,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "What its table says for each of the twenty levels")
        Map<String, List<String>> columns,

        @Schema(description = "Missing when it does not cast spells")
        CastingView casting,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Where a subclass begins, and where it goes on")
        List<Integer> subclassLevels,

        @Schema(requiredMode = RequiredMode.REQUIRED) List<TraitView> features) {

    @Schema(description = "How many skills, and from which ones. When there are none, from all of them")
    public record SkillChoiceView(
            @Schema(requiredMode = RequiredMode.REQUIRED) int count,
            @Schema(requiredMode = RequiredMode.REQUIRED) List<Skill> from) {}

    public record LaterView(
            @Schema(requiredMode = RequiredMode.REQUIRED) List<String> weapons,
            @Schema(requiredMode = RequiredMode.REQUIRED) List<String> armor,
            @Schema(requiredMode = RequiredMode.REQUIRED) int skills,
            @Schema(requiredMode = RequiredMode.REQUIRED) String tools,
            @Schema(requiredMode = RequiredMode.REQUIRED) String text) {}

    static HeroClassView of(HeroClass it) {
        var later = it.later();
        return new HeroClassView(
                EmblemView.of(it.emblem()),
                it.likes(),
                it.complexity(),
                it.die(),
                it.primary(),
                it.saves(),
                new SkillChoiceView(it.skills().count(), it.skills().from()),
                it.weapons(),
                it.armor(),
                it.tools(),
                it.equipment(),
                KitView.of(it.kits()),
                new LaterView(later.weapons(), later.armor(), later.skills(), later.tools(), later.text()),
                it.scores(),
                it.columns(),
                it.casting().map(CastingView::of).orElse(null),
                it.subclassLevels(),
                TraitView.of(it.traits()));
    }

    HeroClass toClass() {
        return new HeroClass(
                emblem.toEmblem(),
                likes,
                complexity,
                die,
                primary,
                saves,
                new SkillChoice(skills.count(), skills.from()),
                weapons,
                armor,
                tools,
                equipment,
                KitView.toKits(kits),
                new Later(
                        multiclass.weapons(),
                        multiclass.armor(),
                        multiclass.skills(),
                        multiclass.tools(),
                        multiclass.text()),
                scores,
                columns,
                Optional.ofNullable(casting).map(CastingView::toCasting),
                subclassLevels,
                TraitView.toTraits(features));
    }
}
