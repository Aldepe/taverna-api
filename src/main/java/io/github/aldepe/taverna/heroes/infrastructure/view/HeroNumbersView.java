package io.github.aldepe.taverna.heroes.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.github.aldepe.taverna.heroes.domain.Reckoned;
import io.github.aldepe.taverna.heroes.domain.Reckoned.Share;
import io.github.aldepe.taverna.heroes.domain.Reckoned.ShareOf;
import io.github.aldepe.taverna.heroes.domain.Reckoning;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Attack;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Caster;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Check;
import io.github.aldepe.taverna.heroes.domain.Reckoning.ClassLevels;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Decision;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Feature;
import io.github.aldepe.taverna.heroes.domain.Reckoning.KnownSpell;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Readiness;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Resource;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Rolled;
import io.github.aldepe.taverna.heroes.domain.Source.SourceKind;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.Change.Degree;
import io.github.aldepe.taverna.rulebook.Change.Grade;
import io.github.aldepe.taverna.rulebook.Change.Sense;
import io.github.aldepe.taverna.rulebook.Change.Way;
import io.github.aldepe.taverna.rulebook.CharacterClass;
import io.github.aldepe.taverna.rulebook.Choice.Of;
import io.github.aldepe.taverna.rulebook.Choice.SpellRange;
import io.github.aldepe.taverna.rulebook.Edge;
import io.github.aldepe.taverna.rulebook.FeatCategory;
import io.github.aldepe.taverna.rulebook.Rest;
import io.github.aldepe.taverna.rulebook.RollRule.Purpose;
import io.github.aldepe.taverna.rulebook.Skill;
import io.github.aldepe.taverna.rulebook.Species.HeroSize;
import io.github.aldepe.taverna.rulebook.Weapon.Property;
import io.github.aldepe.taverna.shared.EntryId;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/** The texts are not here: they are in the catalogue, and the web already has them. */
@JsonInclude(Include.NON_NULL)
@Schema(description = "All the numbers of a character, worked out by the server, and what is left to choose")
public record HeroNumbersView(
        @Schema(requiredMode = RequiredMode.REQUIRED) int level,
        @Schema(requiredMode = RequiredMode.REQUIRED) List<ClassLevelsView> classes,

        @Schema(description = "Its name. Missing until somebody chooses it")
        String species,

        String background,
        @Schema(requiredMode = RequiredMode.REQUIRED) HeroSize size,
        @Schema(requiredMode = RequiredMode.REQUIRED) NumberView proficiency,
        @Schema(requiredMode = RequiredMode.REQUIRED) List<AbilityView> abilities,
        @Schema(requiredMode = RequiredMode.REQUIRED) List<SkillView> skills,
        @Schema(requiredMode = RequiredMode.REQUIRED) NumberView armorClass,
        @Schema(requiredMode = RequiredMode.REQUIRED) NumberView hitPoints,
        @Schema(requiredMode = RequiredMode.REQUIRED) List<HitDiceView> hitDice,
        @Schema(requiredMode = RequiredMode.REQUIRED) CheckView initiative,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "In metres")
        NumberView speed,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Besides walking")
        List<MoveView> moves,

        @Schema(requiredMode = RequiredMode.REQUIRED) NumberView passivePerception,
        @Schema(requiredMode = RequiredMode.REQUIRED) List<SenseView> senses,
        @Schema(requiredMode = RequiredMode.REQUIRED) List<DefenceView> defences,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "In the rolls against death")
        Edge againstDeath,

        @Schema(requiredMode = RequiredMode.REQUIRED) TrainingView training,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "With each action to attack")
        int times,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "From this number of the die, a critical hit")
        int criticalFrom,

        @Schema(requiredMode = RequiredMode.REQUIRED) List<AttackView> attacks,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "What can be added to the damage, or rolled apart")
        List<ExtraView> extras,

        @Schema(requiredMode = RequiredMode.REQUIRED) List<ResourceView> resources,
        @Schema(requiredMode = RequiredMode.REQUIRED) List<CasterView> casters,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "The first one is for the spells of level 1")
        List<Integer> slots,

        @Schema(description = "The slots that come back with a short rest")
        PactView pact,

        @Schema(requiredMode = RequiredMode.REQUIRED) List<KnownSpellView> spells,
        @Schema(requiredMode = RequiredMode.REQUIRED) List<HeroFeatureView> features,
        @Schema(requiredMode = RequiredMode.REQUIRED) List<DecisionView> decisions,
        @Schema(requiredMode = RequiredMode.REQUIRED) LoadView load,

        @Schema(description = "Missing when they cannot turn into anything")
        ShapeshiftingView shapeshifting) {

    @JsonInclude(Include.NON_NULL)
    public record ClassLevelsView(
            @Schema(requiredMode = RequiredMode.REQUIRED) @JsonProperty("class")
            UUID heroClass,

            @Schema(requiredMode = RequiredMode.REQUIRED) String name,
            @Schema(requiredMode = RequiredMode.REQUIRED) int level,
            String subclass) {

        public static ClassLevelsView of(ClassLevels it) {
            return new ClassLevelsView(it.heroClass().value(), it.name(), it.level(), orMissing(it.subclass()));
        }
    }

    @Schema(description = "A number and everything that it comes from")
    public record NumberView(
            @Schema(requiredMode = RequiredMode.REQUIRED) double total,
            @Schema(requiredMode = RequiredMode.REQUIRED) List<ShareView> shares) {

        static NumberView of(Reckoned it) {
            return new NumberView(
                    it.total(), it.shares().stream().map(ShareView::of).toList());
        }
    }

    @JsonInclude(Include.NON_NULL)
    public record ShareView(
            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
            ShareOf of,

            @Schema(description = "The ability, the thing or the feature, or what somebody has written")
            String name,

            @Schema(requiredMode = RequiredMode.REQUIRED) double amount) {

        static ShareView of(Share it) {
            return new ShareView(it.of(), orMissing(it.name()), it.amount());
        }
    }

    @JsonInclude(Include.NON_NULL)
    public record CheckView(
            @Schema(requiredMode = RequiredMode.REQUIRED) NumberView bonus,

            @Schema(description = "Missing when they are not good at it")
            Grade grade,

            @Schema(requiredMode = RequiredMode.REQUIRED) Edge edge) {

        static CheckView of(Check it) {
            return new CheckView(NumberView.of(it.bonus()), it.grade().orElse(null), it.edge());
        }
    }

    public record AbilityView(
            @Schema(requiredMode = RequiredMode.REQUIRED) Ability ability,
            @Schema(requiredMode = RequiredMode.REQUIRED) NumberView score,
            @Schema(requiredMode = RequiredMode.REQUIRED) int modifier,
            @Schema(requiredMode = RequiredMode.REQUIRED) CheckView check,
            @Schema(requiredMode = RequiredMode.REQUIRED) CheckView save) {}

    public record SkillView(
            @Schema(requiredMode = RequiredMode.REQUIRED) Skill skill,
            @Schema(requiredMode = RequiredMode.REQUIRED) Ability ability,
            @Schema(requiredMode = RequiredMode.REQUIRED) CheckView check) {}

    public record HitDiceView(
            @Schema(requiredMode = RequiredMode.REQUIRED) int sides,
            @Schema(requiredMode = RequiredMode.REQUIRED) int count) {}

    public record MoveView(
            @Schema(requiredMode = RequiredMode.REQUIRED) Way way,
            @Schema(requiredMode = RequiredMode.REQUIRED) double metres) {}

    public record SenseView(
            @Schema(requiredMode = RequiredMode.REQUIRED) Sense sense,
            @Schema(requiredMode = RequiredMode.REQUIRED) double metres) {}

    public record DefenceView(
            @Schema(requiredMode = RequiredMode.REQUIRED) Degree degree,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "In words")
            List<String> against) {}

    @Schema(description = "The weapons are kinds of them, such as SIMPLE, or the id of one. The rest is in words")
    public record TrainingView(
            @Schema(requiredMode = RequiredMode.REQUIRED) List<String> weapons,
            @Schema(requiredMode = RequiredMode.REQUIRED) List<String> armor,
            @Schema(requiredMode = RequiredMode.REQUIRED) List<String> tools,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Besides the common one")
            List<String> languages) {}

    @JsonInclude(Include.NON_NULL)
    public record AttackView(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "To roll it. The one of the hands is hands")
            String key,

            @Schema(description = "Missing for the hands") String name,
            @Schema(requiredMode = RequiredMode.REQUIRED) boolean inUse,
            @Schema(requiredMode = RequiredMode.REQUIRED) boolean ranged,
            String range,
            @Schema(requiredMode = RequiredMode.REQUIRED) List<Property> properties,

            @Schema(description = "Only when they know how to use it")
            String mastery,

            @Schema(requiredMode = RequiredMode.REQUIRED) NumberView hit,
            @Schema(requiredMode = RequiredMode.REQUIRED) String dice,
            String withTwoHands,
            @Schema(requiredMode = RequiredMode.REQUIRED) NumberView damage,
            @Schema(requiredMode = RequiredMode.REQUIRED) String type) {

        static AttackView of(Attack it) {
            return new AttackView(
                    it.key(),
                    orMissing(it.name()),
                    it.inUse(),
                    it.ranged(),
                    orMissing(it.range()),
                    it.properties().stream().sorted().toList(),
                    orMissing(it.mastery()),
                    NumberView.of(it.hit()),
                    it.dice(),
                    orMissing(it.withTwoHands()),
                    NumberView.of(it.damage()),
                    it.type());
        }
    }

    public record ExtraView(
            @Schema(requiredMode = RequiredMode.REQUIRED) String name,
            @Schema(requiredMode = RequiredMode.REQUIRED) FeatureRollView roll) {}

    @JsonInclude(Include.NON_NULL)
    public record FeatureRollView(
            @Schema(description = "Missing when it is only a number")
            String dice,

            @Schema(requiredMode = RequiredMode.REQUIRED) int bonus,
            @Schema(requiredMode = RequiredMode.REQUIRED) Purpose as) {

        static FeatureRollView of(Rolled it) {
            return new FeatureRollView(orMissing(it.dice()), it.bonus(), it.purpose());
        }
    }

    @JsonInclude(Include.NON_NULL)
    public record ResourceView(
            @Schema(requiredMode = RequiredMode.REQUIRED) String key,
            @Schema(requiredMode = RequiredMode.REQUIRED) String name,
            @Schema(requiredMode = RequiredMode.REQUIRED) int most,
            @Schema(requiredMode = RequiredMode.REQUIRED) Rest comeback,

            @Schema(description = "How many come back with a short rest, when not all of them do")
            Integer shortly,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "It is spent by points")
            boolean pool,

            FeatureRollView roll,

            @Schema(description = "When it is a spell that they can cast without a slot")
            UUID spell) {

        static ResourceView of(Resource it) {
            return new ResourceView(
                    it.key(),
                    it.name(),
                    it.most(),
                    it.comeback(),
                    it.shortly() > 0 ? it.shortly() : null,
                    it.pool(),
                    it.roll().map(FeatureRollView::of).orElse(null),
                    it.spell().map(EntryId::value).orElse(null));
        }
    }

    public record CasterView(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The class or the subclass")
            String key,

            @Schema(requiredMode = RequiredMode.REQUIRED) String name,
            @Schema(requiredMode = RequiredMode.REQUIRED) Ability ability,
            @Schema(requiredMode = RequiredMode.REQUIRED) NumberView difficulty,
            @Schema(requiredMode = RequiredMode.REQUIRED) NumberView attack) {

        static CasterView of(Caster it) {
            return new CasterView(
                    it.key(), it.name(), it.ability(), NumberView.of(it.difficulty()), NumberView.of(it.attack()));
        }
    }

    public record PactView(
            @Schema(requiredMode = RequiredMode.REQUIRED) int level,
            @Schema(requiredMode = RequiredMode.REQUIRED) int slots) {}

    @JsonInclude(Include.NON_NULL)
    public record KnownSpellView(
            @Schema(requiredMode = RequiredMode.REQUIRED) String key,
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID entry,
            @Schema(requiredMode = RequiredMode.REQUIRED) String name,
            @Schema(requiredMode = RequiredMode.REQUIRED) int level,
            @Schema(requiredMode = RequiredMode.REQUIRED) boolean ritual,
            @Schema(requiredMode = RequiredMode.REQUIRED) boolean concentration,
            @Schema(requiredMode = RequiredMode.REQUIRED) String castingTime,
            @Schema(requiredMode = RequiredMode.REQUIRED) String range,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The class, the feat or the species")
            String from,

            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
            Readiness readiness,

            @Schema(requiredMode = RequiredMode.REQUIRED) Ability ability,

            @Schema(description = "Missing when it does not need one")
            Integer attack,

            @Schema(description = "The saving throw against it")
            Ability save,

            Integer difficulty,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "What is rolled for it as it is, or empty")
            List<SpellDiceView> dice,

            @Schema(description = "The resource that pays for it instead of a slot")
            String free,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "It does not cost anything")
            boolean atWill) {}

    @JsonInclude(Include.NON_NULL)
    public record SpellDiceView(
            @Schema(requiredMode = RequiredMode.REQUIRED) String formula,
            String type,
            @Schema(requiredMode = RequiredMode.REQUIRED) Purpose as) {}

    @JsonInclude(Include.NON_NULL)
    public record HeroFeatureView(
            @Schema(requiredMode = RequiredMode.REQUIRED) String source,

            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
            SourceKind kind,

            @Schema(description = "Where its text is. Missing for what the player has written")
            UUID entry,

            @Schema(description = "Which of the features of that entry. Missing for a feat, which is only one")
            String key,

            @Schema(requiredMode = RequiredMode.REQUIRED) String name,
            @Schema(requiredMode = RequiredMode.REQUIRED) int level) {

        static HeroFeatureView of(Feature it) {
            return new HeroFeatureView(
                    it.source(),
                    it.kind(),
                    it.entry().map(EntryId::value).orElse(null),
                    orMissing(it.key()),
                    it.name(),
                    it.level());
        }
    }

    @JsonInclude(Include.NON_NULL)
    @Schema(description = "Something to choose. What there is to choose from is only a suggestion")
    public record DecisionView(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Where what is picked is saved")
            String path,

            @Schema(requiredMode = RequiredMode.REQUIRED) String source,
            @Schema(requiredMode = RequiredMode.REQUIRED) SourceKind kind,
            UUID entry,

            @Schema(description = "The feature that asks for it. Missing when it is the class or the species itself")
            String trait,

            @Schema(requiredMode = RequiredMode.REQUIRED) Of of,
            @Schema(requiredMode = RequiredMode.REQUIRED) int amount,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Empty for any of them")
            List<String> which,

            FeatCategory category,
            SpellChoiceView spells,

            @Schema(description = "The challenge of the animals")
            Double upTo,

            @Schema(description = "The highest that a score can get to")
            Integer most,

            @Schema(requiredMode = RequiredMode.REQUIRED) List<OptionNameView> options,
            @Schema(requiredMode = RequiredMode.REQUIRED) List<String> picked) {

        static DecisionView of(Decision it) {
            return new DecisionView(
                    it.path(),
                    it.source(),
                    it.kind(),
                    it.entry().map(EntryId::value).orElse(null),
                    orMissing(it.trait()),
                    it.of(),
                    it.amount(),
                    it.which(),
                    it.category().orElse(null),
                    it.spells().map(SpellChoiceView::of).orElse(null),
                    it.upTo().orElse(null),
                    it.of() == Of.INCREASE ? it.most() : null,
                    it.options().stream()
                            .map(option -> new OptionNameView(option.key(), option.name()))
                            .toList(),
                    it.picked());
        }
    }

    public record SpellChoiceView(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Empty for any class")
            List<CharacterClass> lists,

            @Schema(requiredMode = RequiredMode.REQUIRED) int from,
            @Schema(requiredMode = RequiredMode.REQUIRED) int to,
            @Schema(requiredMode = RequiredMode.REQUIRED) boolean ritual) {

        static SpellChoiceView of(SpellRange it) {
            return new SpellChoiceView(it.lists(), it.from(), it.to(), it.ritual());
        }
    }

    public record OptionNameView(
            @Schema(requiredMode = RequiredMode.REQUIRED) String key,
            @Schema(requiredMode = RequiredMode.REQUIRED) String name) {}

    @Schema(description = "In kilos")
    public record LoadView(
            @Schema(requiredMode = RequiredMode.REQUIRED) double carried,
            @Schema(requiredMode = RequiredMode.REQUIRED) double most,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "How many things they are attuned to")
            int attuned) {}

    public record ShapeshiftingView(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The key of what it costs, or empty")
            String resource,

            @Schema(requiredMode = RequiredMode.REQUIRED) double upTo,
            @Schema(requiredMode = RequiredMode.REQUIRED) List<UUID> known) {}

    private static String orMissing(String text) {
        return text.isEmpty() ? null : text;
    }

    private static List<String> sorted(Collection<String> words) {
        return List.copyOf(words);
    }

    public static HeroNumbersView of(Reckoning it) {
        var body = it.body();
        var training = it.training();
        return new HeroNumbersView(
                it.level(),
                it.classes().stream().map(ClassLevelsView::of).toList(),
                orMissing(it.species()),
                orMissing(it.background()),
                it.size(),
                NumberView.of(it.proficiency()),
                Stream.of(Ability.values())
                        .map(ability -> abilityOf(it, ability))
                        .toList(),
                Stream.of(Skill.values())
                        .map(skill -> new SkillView(
                                skill, skill.ability(), CheckView.of(it.skills().get(skill))))
                        .toList(),
                NumberView.of(body.armorClass()),
                NumberView.of(body.hitPoints()),
                body.hitDice().entrySet().stream()
                        .map(dice -> new HitDiceView(dice.getKey(), dice.getValue()))
                        .toList(),
                CheckView.of(body.initiative()),
                NumberView.of(body.speed()),
                body.moves().entrySet().stream()
                        .map(move -> new MoveView(move.getKey(), move.getValue()))
                        .toList(),
                NumberView.of(body.passivePerception()),
                body.senses().entrySet().stream()
                        .map(sense -> new SenseView(sense.getKey(), sense.getValue()))
                        .toList(),
                body.defences().entrySet().stream()
                        .map(some -> new DefenceView(some.getKey(), sorted(some.getValue())))
                        .toList(),
                body.againstDeath(),
                new TrainingView(
                        sorted(training.weapons()),
                        sorted(training.armor()),
                        sorted(training.tools()),
                        sorted(training.languages())),
                it.fight().times(),
                it.fight().criticalFrom(),
                it.fight().attacks().stream().map(AttackView::of).toList(),
                it.fight().extras().stream()
                        .map(extra -> new ExtraView(extra.name(), FeatureRollView.of(extra.roll())))
                        .toList(),
                it.resources().stream().map(ResourceView::of).toList(),
                it.magic().casters().stream().map(CasterView::of).toList(),
                it.magic().slots(),
                it.magic()
                        .pact()
                        .map(pact -> new PactView(pact.level(), pact.slots()))
                        .orElse(null),
                it.magic().spells().stream().map(spell -> spellOf(it, spell)).toList(),
                it.features().stream().map(HeroFeatureView::of).toList(),
                it.decisions().stream().map(DecisionView::of).toList(),
                new LoadView(it.load().carried(), it.load().most(), it.load().attuned()),
                it.shapeshifting()
                        .map(some -> new ShapeshiftingView(
                                some.resource(),
                                some.upTo(),
                                some.known().stream().map(EntryId::value).toList()))
                        .orElse(null));
    }

    private static AbilityView abilityOf(Reckoning it, Ability ability) {
        var score = it.scores().get(ability);
        return new AbilityView(
                ability,
                NumberView.of(score.score()),
                score.modifier(),
                CheckView.of(score.check()),
                CheckView.of(it.saves().get(ability)));
    }

    private static KnownSpellView spellOf(Reckoning sheet, KnownSpell it) {
        var card = it.card();
        var deed = card.deed();
        var save = deed.flatMap(some -> some.save());
        return new KnownSpellView(
                it.key(),
                card.id().value(),
                card.name(),
                card.level(),
                card.ritual(),
                card.concentration(),
                card.castingTime(),
                card.range(),
                it.from(),
                it.readiness(),
                it.ability(),
                deed.flatMap(some -> some.attack()).map(attack -> it.attack()).orElse(null),
                save.orElse(null),
                save.map(ability -> it.difficulty()).orElse(null),
                sheet.diceOf(it, card.level()).stream()
                        .map(dice -> new SpellDiceView(dice.formula().text(), orMissing(dice.type()), dice.purpose()))
                        .toList(),
                it.free().orElse(null),
                it.atWill());
    }
}
