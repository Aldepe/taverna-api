package io.github.aldepe.taverna.catalogue.infrastructure.source;

import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.catalogue.domain.EntrySource;
import io.github.aldepe.taverna.catalogue.domain.Origin.Published;
import io.github.aldepe.taverna.platform.EmblemView;
import io.github.aldepe.taverna.rulebook.Amount;
import io.github.aldepe.taverna.rulebook.Background;
import io.github.aldepe.taverna.rulebook.Casting;
import io.github.aldepe.taverna.rulebook.Change;
import io.github.aldepe.taverna.rulebook.CharacterClass;
import io.github.aldepe.taverna.rulebook.Choice;
import io.github.aldepe.taverna.rulebook.Choice.Of;
import io.github.aldepe.taverna.rulebook.Feat;
import io.github.aldepe.taverna.rulebook.FeatCategory;
import io.github.aldepe.taverna.rulebook.HeroClass;
import io.github.aldepe.taverna.rulebook.Option;
import io.github.aldepe.taverna.rulebook.Skill;
import io.github.aldepe.taverna.rulebook.Species;
import io.github.aldepe.taverna.rulebook.Species.HeroSize;
import io.github.aldepe.taverna.rulebook.Subclass;
import io.github.aldepe.taverna.rulebook.Trait;
import io.github.aldepe.taverna.shared.Emblem;
import io.github.aldepe.taverna.shared.Enamel;
import io.github.aldepe.taverna.shared.EntryId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import tools.jackson.databind.JsonNode;

/**
 * Turns the species, the backgrounds, the feats and the subclasses of the open books into the ones of the catalogue.
 * They are for the rules of 2014, and here they are played with the new ones: a subclass begins at the third level.
 */
final class OpenHero {

    static final int FIRST_OF_A_SUBCLASS = 3;

    private static final double USUAL_SPEED = 9;
    private static final String INCREASE = "Ability Score Increase";

    /** What a background or a species tells about somebody, and does not change anything. */
    private static final String DETAILS = "Details";

    private static final Set<String> ABOUT_THEM = Set.of("Age", "Alignment", "Size", "Languages", "Speed");
    private static final Set<String> ABOUT_THEIR_PAST =
            Set.of("suggested_characteristics", "connection_and_memento", "adventures_and_advancement");

    private static final Pattern SPEED = Pattern.compile("(\\d+) feet");
    private static final Pattern SIZE = Pattern.compile("size is (Small|Medium)", Pattern.CASE_INSENSITIVE);
    private static final Pattern KINDS = Pattern.compile("subrace|chassis|heritage", Pattern.CASE_INSENSITIVE);
    private static final Pattern OR = Pattern.compile(
            "either |your choice of |one of your choice |any one |two of your choice", Pattern.CASE_INSENSITIVE);
    private static final Pattern SOME_LANGUAGES =
            Pattern.compile("\\b(one|two|three)\\b[^.]*\\bchoice\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern CASTER_LIST =
            Pattern.compile("\\b(wizard|cleric|druid|bard|sorcerer|warlock) (?:spell list|cantrips?|spells?)");
    private static final Pattern CASTER_ABILITY =
            Pattern.compile("(?:(Intelligence|Wisdom|Charisma) is your spellcasting ability"
                    + "|spellcasting ability for [^.]*? is (Intelligence|Wisdom|Charisma))");
    private static final Pattern CASTER_ROW = Pattern.compile(
            "^\\|\\s*(\\d+)(?:st|nd|rd|th)?\\s*\\|\\s*(\\d+)\\s*\\|\\s*(\\d+)\\s*\\|([^\\n]+)\\|\\s*$",
            Pattern.MULTILINE);

    private final Map<String, Unwritten> unwritten;
    private final OpenSpells spells;

    OpenHero(Map<String, Unwritten> unwritten, OpenSpells spells) {
        this.unwritten = unwritten;
        this.spells = spells;
    }

    private Emblem emblemOf(JsonNode it, Emblem otherwise) {
        return Optional.ofNullable(unwritten.get(it.path("key").asString()))
                .map(Unwritten::emblem)
                .map(EmblemView::toEmblem)
                .orElse(otherwise);
    }

    Species species(JsonNode it, List<JsonNode> kinds) {
        var traits = new Traits(1);
        traits.add(details(
                it.path("desc").asString(""),
                it.path("traits")
                        .valueStream()
                        .filter(trait -> ABOUT_THEM.contains(nameOf(trait)))
                        .toList()));
        it.path("traits")
                .valueStream()
                .filter(trait -> !ABOUT_THEM.contains(nameOf(trait)) && !isAboutItsKinds(trait))
                .forEach(trait -> traits.add(traitOf(trait)));
        if (!kinds.isEmpty()) {
            traits.add(whichOf(kinds, it));
        }
        var sizes = SIZE.matcher(textOf(it, "Size"))
                .results()
                .map(found -> HeroSize.valueOf(found.group(1).toUpperCase(Locale.ROOT)))
                .toList();
        return new Species(
                emblemOf(it, new Emblem("person", Enamel.IRON)),
                "humanoide",
                sizes.equals(List.of(HeroSize.SMALL)) ? "Pequeño" : "Mediano",
                sizes.isEmpty() ? List.of(HeroSize.MEDIUM, HeroSize.SMALL) : sizes,
                SPEED.matcher(textOf(it, "Speed"))
                        .results()
                        .findFirst()
                        .map(found -> Integer.parseInt(found.group(1)) * EnglishRules.FOOT)
                        .orElse(USUAL_SPEED),
                traits.all());
    }

    private static String nameOf(JsonNode it) {
        return it.path("name").asString().strip().replaceAll("[.:]$", "");
    }

    private static String textOf(JsonNode it, String trait) {
        return it.path("traits")
                .valueStream()
                .filter(each -> trait.equals(nameOf(each)))
                .map(each -> each.path("desc").asString(""))
                .collect(Collectors.joining(" "));
    }

    private static boolean isAboutItsKinds(JsonNode trait) {
        return KINDS.matcher(nameOf(trait)).find();
    }

    private static Trait details(String before, List<JsonNode> about) {
        var text = Stream.concat(
                        Stream.of(EnglishText.clean(before)),
                        about.stream()
                                .map(each -> "**" + nameOf(each) + ".** "
                                        + EnglishText.clean(each.path("desc").asString(""))))
                .filter(paragraph -> !paragraph.isBlank())
                .collect(Collectors.joining("\n\n"));
        return new Trait("details", DETAILS, 1, text, List.of(), List.of());
    }

    private Trait traitOf(JsonNode it) {
        var name = nameOf(it);
        var text = EnglishText.clean(it.path("desc").asString("").replace("**_" + INCREASE + "._**", ""));
        if (name.startsWith(INCREASE)) {
            return new Trait(
                    OpenSpells.slug(name),
                    name,
                    1,
                    text,
                    List.of(),
                    List.of(whoRaises(EnglishRules.raises(text, 1), EnglishRules.chosenRaises(text, 1))));
        }
        return new Trait(
                OpenSpells.slug(name),
                name,
                1,
                text,
                EnglishRules.changes(name, text, 1),
                EnglishRules.choices(text, 1));
    }

    /** Now it is the background that raises the scores. Before, it was the species, and somebody can still play like that. */
    private static Choice whoRaises(List<Change> changes, List<Choice> choices) {
        return optionsOf(
                "eleccion",
                List.of(
                        new Option(
                                "con-el-trasfondo",
                                "Como en las reglas de 2024",
                                "Las puntuaciones ya las aumenta tu trasfondo, así que la especie no suma nada.",
                                List.of(),
                                List.of()),
                        new Option(
                                "con-la-especie",
                                "Como en las reglas de 2014",
                                "La especie suma lo que dice este atributo. Es para quien no lo suma con su trasfondo.",
                                changes,
                                choices)));
    }

    private static Choice optionsOf(String key, List<Option> options) {
        return new Choice(
                key,
                Of.OPTION,
                Amount.ONE,
                1,
                List.of(),
                false,
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Choice.USUAL_MOST,
                options);
    }

    /** The subspecies, each one with everything that it adds. */
    private Trait whichOf(List<JsonNode> kinds, JsonNode species) {
        var written = species.path("traits")
                .valueStream()
                .filter(OpenHero::isAboutItsKinds)
                .findFirst();
        var options = kinds.stream().map(this::kindOf).toList();
        return new Trait(
                "subrace",
                written.map(OpenHero::nameOf).orElse("Subrace"),
                1,
                written.map(trait -> EnglishText.clean(trait.path("desc").asString("")))
                        .orElse(""),
                List.of(),
                List.of(optionsOf("eleccion", options)));
    }

    private Option kindOf(JsonNode it) {
        var traits = it.path("traits").valueStream().map(this::traitOf).toList();
        var text = Stream.concat(
                        Stream.of(EnglishText.clean(it.path("desc").asString(""))),
                        traits.stream().map(trait -> "**" + trait.name() + ".** " + trait.text()))
                .filter(paragraph -> !paragraph.isBlank())
                .collect(Collectors.joining("\n\n"));
        return new Option(
                OpenSpells.slug(nameOf(it)),
                nameOf(it),
                text,
                traits.stream().flatMap(trait -> trait.changes().stream()).toList(),
                traits.stream()
                        .flatMap(trait -> trait.choices().stream().map(choice -> renamed(choice, trait.key())))
                        .toList());
    }

    /** All of the choices of an option are together, so each one needs a different key. */
    private static Choice renamed(Choice it, String trait) {
        return new Choice(
                trait + "-" + it.key(),
                it.of(),
                it.amount(),
                it.level(),
                it.which(),
                it.fromTheClass(),
                it.category(),
                it.spells(),
                it.upTo(),
                it.most(),
                it.options());
    }

    Background background(JsonNode it) {
        var traits = new Traits(1);
        var benefits = it.path("benefits").valueStream().toList();
        for (var benefit : benefits) {
            if ("feature".equals(typeOf(benefit)) || "feat".equals(typeOf(benefit))) {
                var text = EnglishText.clean(benefit.path("desc").asString(""));
                traits.add(new Trait(
                        OpenSpells.slug(nameOf(benefit)),
                        nameOf(benefit),
                        1,
                        text,
                        EnglishRules.changes(nameOf(benefit), text, 1),
                        EnglishRules.choices(text, 1)));
            }
        }
        var skills = about(benefits, "skill_proficiency");
        var some = OR.matcher(skills).results().findFirst();
        var known = EnglishRules.skillsIn(
                some.map(found -> skills.substring(0, found.start())).orElse(skills));
        some.ifPresent(found -> traits.add(chosen(
                "Skill Proficiencies", skills, Of.SKILL, EnglishRules.skillsIn(skills.substring(found.start())))));
        var languages = about(benefits, "language");
        if (SOME_LANGUAGES.matcher(languages).find()) {
            traits.add(chosen("Languages", languages, Of.LANGUAGE, List.of()));
        }
        var past = benefits.stream()
                .filter(benefit -> ABOUT_THEIR_PAST.contains(typeOf(benefit)))
                .toList();
        traits.add(details(it.path("desc").asString(""), past));
        var tools = about(benefits, "tool_proficiency");
        return new Background(
                new Emblem("quill-ink", Enamel.BRASS),
                List.of(),
                Optional.empty(),
                "",
                known,
                tools.startsWith("No ") ? "" : tools,
                about(benefits, "equipment"),
                List.of(),
                traits.all());
    }

    private static String typeOf(JsonNode benefit) {
        return benefit.path("type").asString("");
    }

    private static String about(List<JsonNode> benefits, String type) {
        return benefits.stream()
                .filter(benefit -> type.equals(typeOf(benefit)))
                .map(benefit -> EnglishText.clean(benefit.path("desc").asString("")))
                .collect(Collectors.joining(" "));
    }

    private static Trait chosen(String name, String text, Of of, List<Skill> which) {
        var amount = text.toLowerCase(Locale.ROOT).contains("two of your choice")
                        || text.contains("choice of two")
                        || of == Of.LANGUAGE && text.toLowerCase(Locale.ROOT).startsWith("two")
                ? 2
                : 1;
        return new Trait(
                OpenSpells.slug(name),
                name,
                1,
                text,
                List.of(),
                List.of(EnglishRules.choose("eleccion", of, amount, 1, which)));
    }

    Feat feat(JsonNode it) {
        var benefits = it.path("benefits")
                .valueStream()
                .map(benefit -> EnglishText.clean(benefit.path("desc").asString("")))
                .filter(benefit -> !benefit.isEmpty())
                .toList();
        var text = Stream.concat(
                        Stream.of(EnglishText.clean(it.path("desc").asString(""))),
                        Stream.of(benefits.stream()
                                .map(benefit -> "- " + benefit.replace("\n\n", " "))
                                .collect(Collectors.joining("\n"))))
                .filter(paragraph -> !paragraph.isBlank())
                .collect(Collectors.joining("\n\n"));
        var changes = new ArrayList<Change>(EnglishRules.raises(text, 1));
        changes.addAll(EnglishRules.changes(nameOf(it), text, 1));
        var choices = new ArrayList<Choice>(EnglishRules.chosenRaises(text, 1));
        choices.addAll(EnglishRules.choices(text, 1));
        var requirements = it.path("prerequisite").asString("").replace("*", "").strip();
        return new Feat(
                new Emblem("muscle-up", Enamel.COPPER),
                FeatCategory.GENERAL,
                "N/A".equals(requirements) ? "" : requirements,
                false,
                text,
                changes,
                choices);
    }

    Subclass subclass(JsonNode it) {
        var parent = it.path("subclass_of")
                .path("key")
                .asString(it.path("subclass_of").asString(""));
        var text = it.path("features")
                .valueStream()
                .map(feature -> feature.path("desc").asString(""))
                .collect(Collectors.joining("\n"));
        return new Subclass(
                classOf(parent),
                EnglishText.clean(it.path("desc").asString("")),
                castingOf(text),
                traitsOf(it, isOfTheDocument(parent) ? FIRST_OF_A_SUBCLASS : 1));
    }

    private static String withoutBook(String key) {
        return key.substring(key.indexOf('_') + 1);
    }

    static boolean isOfTheDocument(String classKey) {
        return OpenClass.OF_THE_DOCUMENT.contains(withoutBook(classKey));
    }

    /** Their fighter is the one of the document. */
    private static EntryId classOf(String key) {
        return isOfTheDocument(key)
                ? Published.idFor(EntrySource.SRD, EntryKind.CLASS, withoutBook(key))
                : Published.idFor(EntrySource.OPEN5E, EntryKind.CLASS, key);
    }

    /** What is gained at each level. What does not say when is there from the beginning. */
    List<Trait> traitsOf(JsonNode it, int first) {
        var traits = new Traits(first);
        it.path("features")
                .valueStream()
                .filter(feature -> "CLASS_LEVEL_FEATURE"
                        .equals(feature.path("feature_type").asString("")))
                .map(feature -> featureOf(feature, first))
                .sorted(Comparator.comparingInt(Trait::level))
                .forEach(traits::add);
        return traits.all();
    }

    private Trait featureOf(JsonNode it, int first) {
        var name = nameOf(it);
        var text = EnglishText.clean(it.path("desc").asString(""));
        var level = Math.max(
                first,
                it.path("gained_at")
                        .valueStream()
                        .mapToInt(gained -> gained.path("level").asInt(first))
                        .min()
                        .orElse(first));
        var given = spells.in(text, first);
        // Some of them say that they begin with the last of their spells.
        var since = Math.min(level, given.stream().mapToInt(Change::level).min().orElse(level));
        var changes = new ArrayList<>(EnglishRules.changes(name, text, since));
        changes.addAll(given);
        return new Trait(OpenSpells.slug(name), name, since, text, changes, EnglishRules.choices(text, since));
    }

    /** The ones who learn magic from a subclass have a table with it. */
    private static Optional<Casting> castingOf(String text) {
        var cantrips = new ArrayList<>(Collections.nCopies(HeroClass.LEVELS, 0));
        var prepared = new ArrayList<>(Collections.nCopies(HeroClass.LEVELS, 0));
        var slots = new ArrayList<>(Collections.nCopies(HeroClass.LEVELS, List.<Integer>of()));
        CASTER_ROW.matcher(text).results().forEach(row -> {
            var level = Integer.parseInt(row.group(1)) - 1;
            cantrips.set(level, Integer.parseInt(row.group(2)));
            prepared.set(level, Integer.parseInt(row.group(3)));
            slots.set(
                    level,
                    Stream.of(row.group(4).split("\\|"))
                            .map(String::strip)
                            .filter(cell -> cell.matches("\\d+"))
                            .map(Integer::parseInt)
                            .toList());
        });
        var list = CASTER_LIST.matcher(text).results().findFirst();
        var ability = CASTER_ABILITY.matcher(text).results().findFirst();
        if (slots.getLast().isEmpty() || list.isEmpty() || ability.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Casting(
                Casting.Kind.THIRD,
                EnglishRules.ability(Optional.ofNullable(ability.get().group(1))
                        .orElse(ability.get().group(2))),
                CharacterClass.valueOf(list.get().group(1).toUpperCase(Locale.ROOT)),
                cantrips,
                prepared,
                slots,
                List.of(),
                Optional.empty()));
    }

    /** Some of them with the same name, which here need different keys. */
    private static final class Traits {

        private final List<Trait> some = new ArrayList<>();
        private final Set<String> keys = new HashSet<>();
        private final int first;

        Traits(int first) {
            this.first = first;
        }

        void add(Trait it) {
            if (it.text().isBlank() && it.choices().isEmpty()) {
                return;
            }
            var key = it.key().isEmpty() ? "feature" : it.key();
            for (var number = 2; !keys.add(key); number++) {
                key = it.key() + "-" + number;
            }
            some.add(new Trait(key, it.name(), Math.max(first, it.level()), it.text(), it.changes(), it.choices()));
        }

        List<Trait> all() {
            return List.copyOf(some);
        }
    }
}
