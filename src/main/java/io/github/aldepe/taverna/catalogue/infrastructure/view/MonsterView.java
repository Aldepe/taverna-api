package io.github.aldepe.taverna.catalogue.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.catalogue.domain.Ability;
import io.github.aldepe.taverna.catalogue.domain.Challenge;
import io.github.aldepe.taverna.catalogue.domain.Feature;
import io.github.aldepe.taverna.catalogue.domain.Monster;
import io.github.aldepe.taverna.catalogue.domain.Monster.Detail;
import io.github.aldepe.taverna.catalogue.domain.Monster.LegendaryUses;
import io.github.aldepe.taverna.catalogue.domain.Monster.Numbers;
import io.github.aldepe.taverna.catalogue.domain.Monster.Section;
import io.github.aldepe.taverna.catalogue.domain.Monster.Worth;
import io.github.aldepe.taverna.catalogue.domain.MonsterSize;
import io.github.aldepe.taverna.catalogue.domain.MonsterType;
import io.github.aldepe.taverna.catalogue.domain.Score;
import io.github.aldepe.taverna.platform.EmblemView;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** It has the same shape in the files of the document, in the database and in the contract. */
@JsonInclude(Include.NON_NULL)
@Schema(description = "The whole sheet of a monster")
public record MonsterView(
        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Valid
        EmblemView emblem,

        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
        MonsterType type,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Some of them can be of two sizes")
        @NotEmpty
        @Size(max = 6)
        List<@NotNull MonsterSize> sizes,

        @Schema(description = "When it is a swarm, how big each of them is")
        MonsterSize swarmOf,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "What is between brackets after its type")
        @NotNull
        @Size(max = 200)
        String tags,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 200)
        String alignment,

        @Schema(requiredMode = RequiredMode.REQUIRED) int armorClass,

        @Schema(requiredMode = RequiredMode.REQUIRED) int initiative,

        @Schema(requiredMode = RequiredMode.REQUIRED) int hitPoints,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Such as 20d10 + 40, or empty")
        @NotNull
        @Size(max = 40)
        String hitDice,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 400)
        String speed,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Valid
        AbilitiesView abilities,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Valid
        DetailsView details,

        @Schema(
                requiredMode = RequiredMode.REQUIRED,
                description = "Between 0 and 30. The weakest ones have a fraction")
        @NotNull
        @Size(max = 5)
        String challenge,

        @Schema(requiredMode = RequiredMode.REQUIRED) int experience,

        Integer experienceInLair,
        @Schema(requiredMode = RequiredMode.REQUIRED) int proficiency,
        @Size(max = 60) List<@NotNull @Valid FeatureView> traits,
        @Size(max = 60) List<@NotNull @Valid FeatureView> actions,
        @Size(max = 60) List<@NotNull @Valid FeatureView> bonusActions,
        @Size(max = 60) List<@NotNull @Valid FeatureView> reactions,
        @Size(max = 60) List<@NotNull @Valid FeatureView> legendaryActions,

        @Schema(description = "How many legendary actions it has between one of its turns and the next") @Valid
        LegendaryView legendary) {

    @Schema(description = "An ability, with what it adds to a saving throw")
    public record ScoreView(
            @Schema(requiredMode = RequiredMode.REQUIRED) int score,
            @Schema(requiredMode = RequiredMode.REQUIRED) int save) {

        static ScoreView of(Score score) {
            return new ScoreView(score.score(), score.save());
        }

        Score toScore() {
            return new Score(score, save);
        }
    }

    public record AbilitiesView(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            ScoreView strength,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            ScoreView dexterity,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            ScoreView constitution,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            ScoreView intelligence,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            ScoreView wisdom,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            ScoreView charisma) {

        static AbilitiesView of(Map<Ability, Score> scores) {
            return new AbilitiesView(
                    ScoreView.of(scores.get(Ability.STRENGTH)),
                    ScoreView.of(scores.get(Ability.DEXTERITY)),
                    ScoreView.of(scores.get(Ability.CONSTITUTION)),
                    ScoreView.of(scores.get(Ability.INTELLIGENCE)),
                    ScoreView.of(scores.get(Ability.WISDOM)),
                    ScoreView.of(scores.get(Ability.CHARISMA)));
        }

        Map<Ability, Score> toScores() {
            return Map.of(
                    Ability.STRENGTH, strength.toScore(),
                    Ability.DEXTERITY, dexterity.toScore(),
                    Ability.CONSTITUTION, constitution.toScore(),
                    Ability.INTELLIGENCE, intelligence.toScore(),
                    Ability.WISDOM, wisdom.toScore(),
                    Ability.CHARISMA, charisma.toScore());
        }
    }

    @JsonInclude(Include.NON_NULL)
    @Schema(description = "Lists of words. The ones that it does not have are missing")
    public record DetailsView(
            @Size(max = 1000) String skills,
            @Size(max = 1000) String vulnerabilities,
            @Size(max = 1000) String resistances,
            @Size(max = 1000) String immunities,
            @Size(max = 1000) String gear,
            @Size(max = 1000) String senses,
            @Size(max = 1000) String languages) {

        static DetailsView of(Map<Detail, String> details) {
            return new DetailsView(
                    details.get(Detail.SKILLS),
                    details.get(Detail.VULNERABILITIES),
                    details.get(Detail.RESISTANCES),
                    details.get(Detail.IMMUNITIES),
                    details.get(Detail.GEAR),
                    details.get(Detail.SENSES),
                    details.get(Detail.LANGUAGES));
        }

        Map<Detail, String> toDetails() {
            return Stream.of(
                            written(Detail.SKILLS, skills),
                            written(Detail.VULNERABILITIES, vulnerabilities),
                            written(Detail.RESISTANCES, resistances),
                            written(Detail.IMMUNITIES, immunities),
                            written(Detail.GEAR, gear),
                            written(Detail.SENSES, senses),
                            written(Detail.LANGUAGES, languages))
                    .flatMap(Optional::stream)
                    .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        }

        private static Optional<Map.Entry<Detail, String>> written(Detail detail, String text) {
            return Optional.ofNullable(text).map(it -> Map.entry(detail, it));
        }
    }

    public record LegendaryView(
            @Schema(requiredMode = RequiredMode.REQUIRED) int times,
            @Schema(requiredMode = RequiredMode.REQUIRED) int timesInLair) {}

    public static MonsterView of(Monster monster) {
        var numbers = monster.numbers();
        var worth = monster.worth();
        return new MonsterView(
                EmblemView.of(monster.emblem()),
                monster.type(),
                monster.sizes(),
                monster.swarmOf().orElse(null),
                monster.tags(),
                monster.alignment(),
                numbers.armorClass(),
                numbers.initiative(),
                numbers.hitPoints(),
                numbers.hitDice(),
                numbers.speed(),
                AbilitiesView.of(monster.abilities()),
                DetailsView.of(monster.details()),
                worth.challenge().text(),
                worth.experience(),
                worth.experienceInLair().orElse(null),
                numbers.proficiency(),
                features(monster, Section.TRAITS),
                features(monster, Section.ACTIONS),
                features(monster, Section.BONUS_ACTIONS),
                features(monster, Section.REACTIONS),
                features(monster, Section.LEGENDARY_ACTIONS),
                monster.legendary()
                        .map(uses -> new LegendaryView(uses.times(), uses.timesInLair()))
                        .orElse(null));
    }

    private static List<FeatureView> features(Monster monster, Section section) {
        var features = monster.features(section);
        return features.isEmpty() ? null : FeatureView.of(features);
    }

    public Monster toMonster() {
        return new Monster(
                type,
                sizes,
                Optional.ofNullable(swarmOf),
                tags,
                alignment,
                emblem.toEmblem(),
                new Numbers(armorClass, initiative, hitPoints, hitDice, speed, proficiency),
                abilities.toScores(),
                details.toDetails(),
                new Worth(new Challenge(challenge), experience, Optional.ofNullable(experienceInLair)),
                Map.of(
                        Section.TRAITS, features(traits),
                        Section.ACTIONS, features(actions),
                        Section.BONUS_ACTIONS, features(bonusActions),
                        Section.REACTIONS, features(reactions),
                        Section.LEGENDARY_ACTIONS, features(legendaryActions)),
                Optional.ofNullable(legendary).map(uses -> new LegendaryUses(uses.times(), uses.timesInLair())));
    }

    private static List<Feature> features(List<FeatureView> views) {
        return FeatureView.toFeatures(Objects.requireNonNullElse(views, List.of()));
    }
}
