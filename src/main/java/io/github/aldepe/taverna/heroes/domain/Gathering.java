package io.github.aldepe.taverna.heroes.domain;

import io.github.aldepe.taverna.heroes.domain.Rulebook.Found;
import io.github.aldepe.taverna.heroes.domain.Source.SourceKind;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.Amount;
import io.github.aldepe.taverna.rulebook.Background;
import io.github.aldepe.taverna.rulebook.Casting;
import io.github.aldepe.taverna.rulebook.Change;
import io.github.aldepe.taverna.rulebook.Change.Field;
import io.github.aldepe.taverna.rulebook.Change.Grade;
import io.github.aldepe.taverna.rulebook.Choice;
import io.github.aldepe.taverna.rulebook.Choice.Of;
import io.github.aldepe.taverna.rulebook.Choice.SpellRange;
import io.github.aldepe.taverna.rulebook.Feat;
import io.github.aldepe.taverna.rulebook.FeatCategory;
import io.github.aldepe.taverna.rulebook.Free;
import io.github.aldepe.taverna.rulebook.HeroClass;
import io.github.aldepe.taverna.rulebook.Skill;
import io.github.aldepe.taverna.rulebook.Species;
import io.github.aldepe.taverna.rulebook.Species.HeroSize;
import io.github.aldepe.taverna.rulebook.Subclass;
import io.github.aldepe.taverna.rulebook.Trait;
import io.github.aldepe.taverna.shared.EntryId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Goes through everything that a character is made of, and gathers what they have, what it changes and what they have to
 * choose. It does not work out any number: some of them need the scores, and the scores are not known until the end.
 */
final class Gathering {

    /** The points of a background, which go to two or three of its abilities. */
    private static final int POINTS_OF_A_BACKGROUND = 3;
    /** Besides the common one, that everybody speaks. */
    private static final int LANGUAGES = 2;

    static final String SKILLS = "skills";
    static final String SUBCLASS = "subclass";
    static final String CANTRIPS = "cantrips";
    static final String BOOK = "book";
    static final String SPELLS = "spells";
    static final String ABILITIES = "abilities";
    static final String FEAT = "feat";
    static final String SIZE = "size";
    static final String TOOLS = "tools";
    static final String LANGUAGES_PATH = "character/languages";

    /** A feature that the character has. */
    record Gained(Source source, String key, String name, int level) {}

    /** Something that changes, because of a feature or because of what somebody has picked. */
    record Live(Source source, String trait, Change change) {}

    /** Something that they have to choose, and what they have picked. */
    record Open(String path, Source source, String trait, Choice choice, List<String> picked) {}

    enum How {
        CANTRIP,
        /** Without having to prepare it. */
        ALWAYS,
        PREPARED,
        /** It is in the book, and nobody has prepared it. */
        BOOK
    }

    record Known(Source source, EntryId spell, Optional<Free> free, How how) {}

    record Caster(Source source, Casting casting) {}

    final List<Source> classes = new ArrayList<>();
    final List<Gained> gained = new ArrayList<>();
    final List<Live> changes = new ArrayList<>();
    final List<Open> open = new ArrayList<>();
    final List<Known> known = new ArrayList<>();
    final List<Caster> casters = new ArrayList<>();
    final Map<String, Ability> castingAbilities = new HashMap<>();
    final Map<String, String> subclasses = new HashMap<>();
    final Set<String> mastered = new LinkedHashSet<>();
    final Set<String> weapons = new LinkedHashSet<>();
    final Set<String> armor = new LinkedHashSet<>();
    final Set<String> tools = new LinkedHashSet<>();
    Optional<Found<Species>> species = Optional.empty();
    HeroSize size = HeroSize.MEDIUM;

    private final Build build;
    private final Rulebook book;
    private final int level;
    private final Map<String, String> decided = new HashMap<>();

    Gathering(Build build, Rulebook book, int level) {
        this.build = build;
        this.book = book;
        this.level = level;
        build.species().flatMap(id -> book.find(id, Species.class)).ifPresent(this::enterSpecies);
        build.background().flatMap(id -> book.find(id, Background.class)).ifPresent(this::enterBackground);
        enterClasses();
        build.traits().forEach(this::enterOwn);
    }

    private static Choice choice(String key, Of of, Amount amount, List<String> which) {
        return new Choice(
                key,
                of,
                amount,
                1,
                which,
                false,
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Choice.USUAL_MOST,
                List.of());
    }

    private static Choice spells(String key, int amount, Casting casting, int from, int to) {
        return new Choice(
                key,
                Of.SPELL,
                new Amount.Fixed(amount),
                1,
                List.of(),
                false,
                Optional.empty(),
                Optional.of(new SpellRange(List.of(casting.list()), from, to, false, Optional.empty())),
                Optional.empty(),
                Choice.USUAL_MOST,
                List.of());
    }

    private static List<String> names(List<? extends Enum<?>> values) {
        return values.stream().map(Enum::name).toList();
    }

    private void enterSpecies(Found<Species> found) {
        species = Optional.of(found);
        var source = source(found.id(), SourceKind.SPECIES, found.name());
        var sizes = found.option().sizes();
        size = sizes.isEmpty() ? HeroSize.MEDIUM : sizes.getFirst();
        if (sizes.size() > 1) {
            decide(source, "", source.key() + "/" + SIZE, choice(SIZE, Of.SIZE, Amount.ONE, names(sizes)));
        }
        enter(source, found.option().traits());
        decide(source, "", LANGUAGES_PATH, choice("languages", Of.LANGUAGE, new Amount.Fixed(LANGUAGES), List.of()));
    }

    private Source source(EntryId id, SourceKind kind, String name) {
        return Source.of(id.toString(), kind, name, Optional.of(id), level);
    }

    private void enterBackground(Found<Background> found) {
        var source = source(found.id(), SourceKind.BACKGROUND, found.name());
        var background = found.option();
        changes.add(new Live(
                source, "", new Change.Proficiency(1, Field.SKILL, names(background.skills()), Grade.PROFICIENT)));
        enterTools(source, background.tools());
        decide(
                source,
                "",
                source.key() + "/" + ABILITIES,
                choice(
                        ABILITIES,
                        Of.INCREASE,
                        new Amount.Fixed(POINTS_OF_A_BACKGROUND),
                        names(background.abilities())));
        var path = source.key() + "/" + FEAT;
        background
                .feat()
                .flatMap(id -> book.find(id, Feat.class))
                .ifPresentOrElse(
                        feat -> enterFeat(feat, path + "/" + feat.id(), background.featOption()),
                        () -> decide(source, "", path, originFeat()));
        enter(source, background.traits());
    }

    /** The backgrounds of the old rules do not say which one. */
    private static Choice originFeat() {
        return new Choice(
                FEAT,
                Of.FEAT,
                Amount.ONE,
                1,
                List.of(),
                false,
                Optional.of(FeatCategory.ORIGIN),
                Optional.empty(),
                Optional.empty(),
                Choice.USUAL_MOST,
                List.of());
    }

    private void enterFeat(Found<Feat> found, String path, String option) {
        var source = Source.of(path, SourceKind.FEAT, found.name(), Optional.of(found.id()), level);
        var feat = found.option();
        gained.add(new Gained(source, "", found.name(), 1));
        feat.choices().stream()
                .filter(choice -> !option.isEmpty()
                        && choice.options().stream().anyMatch(it -> it.key().equals(option)))
                .forEach(choice -> decided.put(path + "/" + choice.key(), option));
        follow(source, found.name(), path, feat.changes(), feat.choices());
    }

    private void enterClasses() {
        var levels = new LinkedHashMap<EntryId, Integer>();
        build.levels().stream().limit(level).forEach(each -> levels.merge(each.heroClass(), 1, Integer::sum));
        levels.forEach((id, times) ->
                book.find(id, HeroClass.class).ifPresent(found -> enterClass(found, times, classes.isEmpty())));
    }

    private void enterClass(Found<HeroClass> found, int times, boolean first) {
        var heroClass = found.option();
        var later = heroClass.later();
        var source = Source.ofClass(found.id(), found.name(), times, heroClass);
        classes.add(source);
        weapons.addAll(first ? heroClass.weapons() : later.weapons());
        armor.addAll(first ? heroClass.armor() : later.armor());
        enterTools(source, first ? heroClass.tools() : later.tools());
        if (first) {
            changes.add(new Live(
                    source, "", new Change.Proficiency(1, Field.SAVE, names(heroClass.saves()), Grade.PROFICIENT)));
        }
        var skills = first ? heroClass.skills().count() : later.skills();
        decide(
                source,
                "",
                source.key() + "/" + SKILLS,
                choice(SKILLS, Of.SKILL, new Amount.Fixed(skills), skillsOf(source)));
        enter(source, heroClass.traits());
        heroClass.casting().ifPresent(casting -> enterMagic(source, source.key(), casting));
        if (times >= heroClass.subclassLevel()) {
            decide(source, "", source.key() + "/" + SUBCLASS, choice(SUBCLASS, Of.SUBCLASS, Amount.ONE, List.of()));
        }
    }

    private static List<String> skillsOf(Source source) {
        return source.heroClass().map(it -> names(it.skills().from())).orElse(List.of());
    }

    private void enterSubclass(Source ofClass, Found<Subclass> found) {
        subclasses.put(ofClass.key(), found.name());
        var source = ofClass.subclass(found.id(), found.name());
        found.option().casting().ifPresent(casting -> enterMagic(source, source.key(), casting));
        enter(source, found.option().traits());
    }

    private void enterMagic(Source source, String path, Casting casting) {
        casters.add(new Caster(source, casting));
        castingAbilities.put(source.key(), casting.ability());
        var cantrips = casting.cantripsAt(source.level());
        var best = casting.bestSpellAt(source.level());
        decide(source, "", path + "/" + CANTRIPS, spells(CANTRIPS, cantrips, casting, 0, 0));
        if (best == 0) {
            return;
        }
        casting.book()
                .ifPresent(it -> decide(
                        source, "", path + "/" + BOOK, spells(BOOK, it.sizeAt(source.level()), casting, 1, best)));
        decide(source, "", path + "/" + SPELLS, spells(SPELLS, casting.preparedAt(source.level()), casting, 1, best));
    }

    private void enterOwn(OwnTrait trait) {
        var source = Source.of("own/" + trait.id(), SourceKind.OWN, trait.name(), Optional.empty(), level);
        gained.add(new Gained(source, trait.id().toString(), trait.name(), 1));
        follow(source, trait.name(), source.key(), trait.changes(), List.of());
    }

    private void enter(Source source, List<Trait> traits) {
        traits.stream().filter(trait -> trait.level() <= source.level()).forEach(trait -> {
            gained.add(new Gained(source, trait.key(), trait.name(), trait.level()));
            follow(source, trait.name(), source.key() + "/" + trait.key(), trait.changes(), trait.choices());
        });
    }

    private void follow(Source source, String trait, String path, List<Change> some, List<Choice> choices) {
        some.stream()
                .filter(change -> change.level() <= source.level())
                .forEach(change -> changes.add(new Live(source, trait, change)));
        choices.stream()
                .filter(choice -> choice.level() <= source.level())
                .forEach(choice -> decide(source, trait, path + "/" + choice.key(), choice));
    }

    /** What the background has already decided is not a question. */
    private void decide(Source source, String trait, String path, Choice choice) {
        var already = Optional.ofNullable(decided.get(path));
        var picked = already.map(List::of).orElseGet(() -> build.pickedAt(path));
        if (already.isEmpty()) {
            open.add(new Open(path, source, trait, choice, picked));
        }
        var times = new HashMap<String, Integer>();
        for (var value : picked) {
            var nth = times.merge(value, 1, Integer::sum);
            take(source, trait, path + "/" + value + (nth > 1 ? "~" + nth : ""), choice, value);
        }
    }

    private void take(Source source, String trait, String path, Choice choice, String value) {
        var option = choice.options().stream()
                .filter(each -> each.key().equals(value))
                .findFirst();
        if (option.isPresent()) {
            var it = option.get();
            follow(source, it.name(), path, it.changes(), it.choices());
            return;
        }
        switch (choice.of()) {
            case FEAT -> part(value, Feat.class).ifPresent(feat -> enterFeat(feat, path, ""));
            case SUBCLASS -> part(value, Subclass.class).ifPresent(subclass -> enterSubclass(source, subclass));
            case SKILL -> learn(source, trait, Field.SKILL, value, Grade.PROFICIENT);
            case EXPERTISE -> learn(source, trait, Field.SKILL, value, Grade.EXPERT);
            case TOOL -> learn(source, trait, Field.TOOL, value, Grade.PROFICIENT);
            case SKILL_OR_TOOL ->
                learn(source, trait, isSkill(value) ? Field.SKILL : Field.TOOL, value, Grade.PROFICIENT);
            case LANGUAGE -> learn(source, trait, Field.LANGUAGE, value, Grade.PROFICIENT);
            case MASTERY -> mastered.add(value);
            case ABILITY -> named(Ability.values(), value).ifPresent(it -> castingAbilities.put(source.key(), it));
            case INCREASE ->
                named(Ability.values(), value)
                        .ifPresent(
                                it -> changes.add(new Live(source, trait, new Change.Raise(1, it, 1, choice.most()))));
            case SIZE -> named(HeroSize.values(), value).ifPresent(it -> size = it);
            case SPELL -> Rulebook.idIn(value).ifPresent(spell -> known.add(knownBy(source, choice, spell)));
            // An option that is not there any more, or an animal, which only matters when they turn into it.
            case OPTION, BEAST -> {}
        }
    }

    private static Known knownBy(Source source, Choice choice, EntryId spell) {
        var range = choice.spells();
        var isACantrip = range.filter(it -> it.to() == 0).isPresent();
        var how = switch (choice.key()) {
            case BOOK -> How.BOOK;
            case SPELLS -> How.PREPARED;
            default -> isACantrip ? How.CANTRIP : How.ALWAYS;
        };
        return new Known(source, spell, range.flatMap(SpellRange::free), how);
    }

    private <T extends io.github.aldepe.taverna.rulebook.HeroOption> Optional<Found<T>> part(
            String value, Class<T> kind) {
        return Rulebook.idIn(value).flatMap(id -> book.find(id, kind));
    }

    private void learn(Source source, String trait, Field field, String what, Grade grade) {
        var name = field == Field.TOOL ? book.nameOfThing(what) : what;
        changes.add(new Live(source, trait, new Change.Proficiency(1, field, List.of(name), grade)));
    }

    private void enterTools(Source source, String text) {
        var box = Toolbox.in(text);
        tools.addAll(box.known());
        if (box.toChoose() > 0) {
            decide(
                    source,
                    "",
                    source.key() + "/" + TOOLS,
                    choice(TOOLS, Of.TOOL, new Amount.Fixed(box.toChoose()), box.kinds()));
        }
    }

    static boolean isSkill(String name) {
        return named(Skill.values(), name).isPresent();
    }

    static <E extends Enum<E>> Optional<E> named(E[] values, String name) {
        return Stream.of(values).filter(value -> value.name().equals(name)).findFirst();
    }
}
