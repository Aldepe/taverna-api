package io.github.aldepe.taverna.catalogue.infrastructure.source;

import io.github.aldepe.taverna.rulebook.Amount;
import io.github.aldepe.taverna.rulebook.Casting;
import io.github.aldepe.taverna.rulebook.Change;
import io.github.aldepe.taverna.rulebook.Choice;
import io.github.aldepe.taverna.rulebook.Choice.Of;
import io.github.aldepe.taverna.rulebook.FeatCategory;
import io.github.aldepe.taverna.rulebook.HeroClass;
import io.github.aldepe.taverna.rulebook.HeroClass.Later;
import io.github.aldepe.taverna.rulebook.HeroClass.SkillChoice;
import io.github.aldepe.taverna.rulebook.Trait;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import tools.jackson.databind.JsonNode;

/** Turns a whole class of the open books into one of the catalogue. There are only the ones that the document does not have. */
final class OpenClass {

    static final Set<String> OF_THE_DOCUMENT = Set.of(
            "barbarian",
            "bard",
            "cleric",
            "druid",
            "fighter",
            "monk",
            "paladin",
            "ranger",
            "rogue",
            "sorcerer",
            "warlock",
            "wizard");

    private static final int HIGHEST_SPELL = 9;
    private static final List<Integer> IMPROVEMENTS = List.of(4, 8, 12, 16, 19);

    /** "**Armor:** Light armor, shields" or "|Armor Training|Light armor|". */
    private static final String FACT = "(?:\\*\\*%1$s:\\*\\*|\\|%1$s\\|)\\s*([^|\\n]+)";

    private static final Pattern SKILL_COUNT = Pattern.compile("choose (\\d|two|three|four)", Pattern.CASE_INSENSITIVE);
    private static final Pattern IMPROVEMENT = Pattern.compile("^(?:Ability Score )?Improvement$");
    private static final Pattern SUBCLASS = Pattern.compile("Subclass|Archetype");
    private static final Pattern EXTRA_ATTACKS = Pattern.compile("^(?:Extra Attack|Multiattack)$");
    private static final Map<String, Integer> NUMBERS = Map.of("two", 2, "three", 3, "four", 4);

    private final Unwritten unwritten;
    private final OpenHero heroes;

    OpenClass(Unwritten unwritten, OpenHero heroes) {
        this.unwritten = unwritten;
        this.heroes = heroes;
    }

    HeroClass read(JsonNode it) {
        var facts = Stream.of("PROFICIENCIES", "CORE_TRAITS_TABLE", "STARTING_EQUIPMENT")
                .flatMap(type -> features(it, type))
                .map(feature -> feature.path("desc").asString(""))
                .collect(Collectors.joining("\n"));
        var skills = fact(facts, "Skills", "Skill Proficiencies");
        var tools = fact(facts, "Tools", "Tool Proficiencies");
        var armor = armorIn(fact(facts, "Armor", "Armor Training"));
        var weapons = weaponsIn(fact(facts, "Weapons", "Weapon Proficiencies"));
        return new HeroClass(
                unwritten.emblem().toEmblem(),
                unwritten.likes(),
                unwritten.complexity(),
                Integer.parseInt(it.path("hit_dice").asString().substring(1)),
                unwritten.primary(),
                it.path("saving_throws")
                        .valueStream()
                        .map(save -> EnglishRules.ability(save.path("name").asString()))
                        .toList(),
                new SkillChoice(countIn(skills), EnglishRules.skillsIn(skills)),
                weapons,
                armor,
                "None".equals(tools) ? "" : tools,
                equipmentOf(it, facts),
                List.of(),
                new Later(
                        weapons,
                        armor.stream().filter(kind -> !"HEAVY".equals(kind)).toList(),
                        0,
                        "",
                        ""),
                unwritten.scores(),
                columnsOf(it),
                Optional.ofNullable(unwritten.list()).map(list -> castingOf(it)),
                List.of(OpenHero.FIRST_OF_A_SUBCLASS),
                traitsOf(it));
    }

    private static Stream<JsonNode> features(JsonNode it, String type) {
        return it.path("features")
                .valueStream()
                .filter(feature -> type.equals(feature.path("feature_type").asString("")));
    }

    private static String fact(String facts, String... names) {
        return Stream.of(names)
                .flatMap(name ->
                        Pattern.compile(FACT.formatted(name)).matcher(facts).results())
                .map(found -> found.group(1).strip())
                .findFirst()
                .orElse("");
    }

    private static int countIn(String skills) {
        return SKILL_COUNT
                .matcher(skills)
                .results()
                .map(found -> found.group(1).toLowerCase(Locale.ROOT))
                .map(word -> NUMBERS.containsKey(word) ? NUMBERS.get(word) : Integer.parseInt(word))
                .findFirst()
                .orElse(2);
    }

    private static List<String> armorIn(String text) {
        var words = text.toLowerCase(Locale.ROOT);
        return Stream.of("LIGHT", "MEDIUM", "HEAVY", "SHIELD")
                .filter(kind -> words.contains(kind.toLowerCase(Locale.ROOT))
                        || words.startsWith("all armor") && !"SHIELD".equals(kind))
                .toList();
    }

    private static List<String> weaponsIn(String text) {
        var words = text.toLowerCase(Locale.ROOT);
        return Stream.of("SIMPLE", "MARTIAL")
                .filter(kind -> words.contains(kind.toLowerCase(Locale.ROOT)))
                .toList();
    }

    private static String equipmentOf(JsonNode it, String facts) {
        return features(it, "STARTING_EQUIPMENT")
                .map(feature -> EnglishText.clean(feature.path("desc").asString("")))
                .findFirst()
                .orElseGet(() -> fact(facts, "Starting Equipment"));
    }

    private static Map<String, List<String>> columnsOf(JsonNode it) {
        return features(it, "CLASS_TABLE_DATA")
                .collect(Collectors.toMap(
                        feature -> feature.path("name").asString(), OpenClass::columnOf, (first, other) -> first));
    }

    private static List<String> columnOf(JsonNode feature) {
        var values = new ArrayList<>(Collections.nCopies(HeroClass.LEVELS, ""));
        feature.path("data_for_class_table")
                .valueStream()
                .forEach(cell -> values.set(
                        cell.path("level").asInt() - 1,
                        cell.path("column_value").asString("").replace("—", "")));
        return values;
    }

    private static List<Integer> numbers(List<String> column) {
        return column.stream()
                .map(value -> value.matches("\\d+") ? Integer.parseInt(value) : 0)
                .toList();
    }

    private Casting castingOf(JsonNode it) {
        var columns = columnsOf(it);
        var nothing = Collections.nCopies(HeroClass.LEVELS, "");
        var slots = features(it, "SPELL_SLOTS")
                .sorted(Comparator.comparing(feature -> feature.path("name").asString()))
                .limit(HIGHEST_SPELL)
                .map(feature -> numbers(columnOf(feature)))
                .toList();
        return new Casting(
                Casting.Kind.FULL,
                unwritten.ability(),
                unwritten.list(),
                numbers(columns.getOrDefault("Cantrips Known", nothing)),
                unwritten.prepared() == null
                        ? numbers(columns.getOrDefault("Spells Known", nothing))
                        : unwritten.prepared(),
                IntStream.range(0, HeroClass.LEVELS)
                        .mapToObj(level -> slots.stream()
                                .map(column -> column.get(level))
                                .filter(number -> number > 0)
                                .toList())
                        .toList(),
                List.of(),
                Optional.ofNullable(unwritten.book()).map(book -> new Casting.Book(book.first(), book.eachLevel())));
    }

    /** Also the lists to choose from, such as the stratagems, because they are only written there. */
    private List<Trait> traitsOf(JsonNode it) {
        var lists = features(it, "CLASS_FEATURE_OPTION_LIST")
                .map(feature -> new Trait(
                        OpenSpells.slug(feature.path("name").asString()),
                        feature.path("name").asString(),
                        2,
                        EnglishText.clean(feature.path("desc").asString("")),
                        List.of(),
                        List.of()));
        return Stream.concat(
                        heroes.traitsOf(it, 1).stream()
                                .filter(trait -> !SUBCLASS.matcher(trait.name()).find())
                                .map(OpenClass::withItsRules),
                        lists)
                .toList();
    }

    /** What every class has, whatever each book calls it. */
    private static Trait withItsRules(Trait it) {
        if (IMPROVEMENT.matcher(it.name()).find()) {
            var steps = IntStream.range(0, IMPROVEMENTS.size())
                    .mapToObj(place -> new Amount.Step(IMPROVEMENTS.get(place), place + 1.0))
                    .toList();
            var feats = new Choice(
                    "eleccion",
                    Of.FEAT,
                    new Amount.Steps(steps),
                    it.level(),
                    List.of(),
                    false,
                    Optional.of(FeatCategory.GENERAL),
                    Optional.empty(),
                    Optional.empty(),
                    Choice.USUAL_MOST,
                    List.of());
            return new Trait(it.key(), it.name(), it.level(), it.text(), List.of(), List.of(feats));
        }
        if (EXTRA_ATTACKS.matcher(it.name()).find()) {
            return new Trait(
                    it.key(),
                    it.name(),
                    it.level(),
                    it.text(),
                    List.of(new Change.Attacks(it.level(), 2)),
                    it.choices());
        }
        return it;
    }
}
