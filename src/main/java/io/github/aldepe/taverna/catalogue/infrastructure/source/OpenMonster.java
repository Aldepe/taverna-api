package io.github.aldepe.taverna.catalogue.infrastructure.source;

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
import io.github.aldepe.taverna.catalogue.domain.Uses;
import io.github.aldepe.taverna.catalogue.domain.UsesPer;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.shared.Emblem;
import io.github.aldepe.taverna.shared.Enamel;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import tools.jackson.databind.JsonNode;

/** Turns a monster of the open books into one of the catalogue. */
final class OpenMonster {

    private static final int AVERAGE = 10;
    private static final int USUAL_LEGENDARY_ACTIONS = 3;
    private static final int MAX_NAME_LENGTH = 100;
    private static final Map<Double, String> FRACTIONS = Map.of(0.125, "1/8", 0.25, "1/4", 0.5, "1/2");
    private static final List<String> WAYS = List.of("burrow", "climb", "fly", "swim");
    private static final List<String> SENSES = List.of("blindsight", "darkvision", "tremorsense", "truesight");

    private static final Pattern LEGENDARY = Pattern.compile("can take (\\d) legendary actions");
    private static final Pattern DAILY = Pattern.compile("\\s*\\((\\d+)/ ?Day\\)", Pattern.CASE_INSENSITIVE);
    private static final Pattern RECHARGE = Pattern.compile("\\s*\\(Recharge (\\d)(?:[-–]6)?\\)");
    private static final Pattern AFTER_REST = Pattern.compile("\\s*\\(Recharge[^)]*Rest\\)");
    private static final Pattern FIRST_WORDS = Pattern.compile("^[^:.!]{1,60}[:.!]|^.{1,60}(?= )");

    /** Nobody has chosen a drawing for each of them, so it is the one of its type. */
    private static final Map<MonsterType, Emblem> EMBLEMS = new EnumMap<>(Map.ofEntries(
            Map.entry(MonsterType.ABERRATION, new Emblem("brain-tentacle", Enamel.PURPLE)),
            Map.entry(MonsterType.BEAST, new Emblem("wolf-head", Enamel.BROWN)),
            Map.entry(MonsterType.CELESTIAL, new Emblem("angel-wings", Enamel.GOLD)),
            Map.entry(MonsterType.CONSTRUCT, new Emblem("golem-head", Enamel.IRON)),
            Map.entry(MonsterType.DRAGON, new Emblem("dragon-head", Enamel.RED)),
            Map.entry(MonsterType.ELEMENTAL, new Emblem("whirlwind", Enamel.SKY)),
            Map.entry(MonsterType.FEY, new Emblem("fairy", Enamel.GREEN)),
            Map.entry(MonsterType.FIEND, new Emblem("daemon-pull", Enamel.WINE)),
            Map.entry(MonsterType.GIANT, new Emblem("giant", Enamel.ORANGE)),
            Map.entry(MonsterType.HUMANOID, new Emblem("cowled", Enamel.BLUE)),
            Map.entry(MonsterType.MONSTROSITY, new Emblem("monster-grasp", Enamel.COPPER)),
            Map.entry(MonsterType.OOZE, new Emblem("slime", Enamel.OLIVE)),
            Map.entry(MonsterType.PLANT, new Emblem("evil-tree", Enamel.MOSS)),
            Map.entry(MonsterType.UNDEAD, new Emblem("skeleton", Enamel.BLACK))));

    private OpenMonster() {}

    static Monster read(JsonNode it) {
        var type = MonsterType.valueOf(key(it.path("type")));
        return new Monster(
                type,
                List.of(sizeOf(key(it.path("size")))),
                Optional.empty(),
                it.path("subcategory").asString(""),
                it.path("alignment").asString(""),
                EMBLEMS.get(type),
                numbersOf(it),
                scoresOf(it),
                detailsOf(it),
                new Worth(
                        new Challenge(challenge(it.path("challenge_rating").asDouble())),
                        it.path("experience_points").asInt(),
                        Optional.empty()),
                featuresOf(it),
                legendaryOf(it));
    }

    private static String key(JsonNode it) {
        return it.path("key").asString().toUpperCase(Locale.ROOT);
    }

    /** One of the books has something bigger than what is gargantuan. */
    private static MonsterSize sizeOf(String key) {
        return "TITANIC".equals(key) ? MonsterSize.GARGANTUAN : MonsterSize.valueOf(key);
    }

    private static Numbers numbersOf(JsonNode it) {
        return new Numbers(
                it.path("armor_class").asInt(),
                it.path("initiative_bonus").asInt(),
                it.path("hit_points").asInt(),
                it.path("hit_dice").asString("").replaceAll("\\s*([+-])\\s*", " $1 "),
                speedOf(it.path("speed")),
                proficiency(it.path("challenge_rating").asDouble()));
    }

    private static String speedOf(JsonNode speed) {
        var others = WAYS.stream()
                .filter(way -> speed.path(way).asInt(0) > 0)
                .map(way -> way + " " + feet(speed.path(way)) + (isHovering(way, speed) ? " (hover)" : ""));
        return Stream.concat(Stream.of(feet(speed.path("walk"))), others).collect(Collectors.joining(", "));
    }

    private static boolean isHovering(String way, JsonNode speed) {
        return "fly".equals(way) && speed.path("hover").asBoolean(false);
    }

    private static String feet(JsonNode distance) {
        return distance.asInt(0) + " ft.";
    }

    /** It is not written, and it always goes with the challenge. */
    private static int proficiency(double challenge) {
        return 2 + Math.max(0, ((int) Math.ceil(challenge) - 1) / 4);
    }

    private static String challenge(double rating) {
        return FRACTIONS.getOrDefault(rating, String.valueOf((int) rating));
    }

    private static Map<Ability, Score> scoresOf(JsonNode it) {
        var scores = new EnumMap<Ability, Score>(Ability.class);
        for (var ability : Ability.values()) {
            var name = ability.name().toLowerCase(Locale.ROOT);
            var score = it.path("ability_scores").path(name).asInt(AVERAGE);
            var save = it.path("saving_throws_all").path(name).asInt(Ability.modifier(score));
            scores.put(ability, new Score(score, save));
        }
        return scores;
    }

    private static Map<Detail, String> detailsOf(JsonNode it) {
        var details = new EnumMap<Detail, String>(Detail.class);
        details.put(
                Detail.SKILLS,
                it.path("skill_bonuses")
                        .propertyStream()
                        .map(skill -> titled(skill.getKey()) + " "
                                + "%+d".formatted(skill.getValue().asInt()))
                        .collect(Collectors.joining(", ")));
        var defences = it.path("resistances_and_immunities");
        details.put(Detail.VULNERABILITIES, words(defences, "damage_vulnerabilities_display"));
        details.put(Detail.RESISTANCES, words(defences, "damage_resistances_display"));
        details.put(
                Detail.IMMUNITIES,
                Stream.of(words(defences, "damage_immunities_display"), words(defences, "condition_immunities_display"))
                        .filter(words -> !words.isEmpty())
                        .collect(Collectors.joining("; ")));
        details.put(Detail.SENSES, sensesOf(it));
        details.put(Detail.LANGUAGES, words(it.path("languages"), "as_string"));
        return details;
    }

    private static String words(JsonNode it, String name) {
        return it.path(name).asString("").strip();
    }

    /** From "sleight_of_hand". */
    private static String titled(String key) {
        return Stream.of(key.split("_"))
                .map(word -> "of".equals(word) ? word : Character.toUpperCase(word.charAt(0)) + word.substring(1))
                .collect(Collectors.joining(" "));
    }

    private static String sensesOf(JsonNode it) {
        var some = SENSES.stream()
                .filter(sense -> it.path(sense + "_range").asInt(0) > 0)
                .map(sense -> titled(sense) + " " + feet(it.path(sense + "_range")));
        return Stream.concat(
                        some,
                        Stream.of("Passive Perception "
                                + it.path("passive_perception").asInt(AVERAGE)))
                .collect(Collectors.joining(", "));
    }

    private static Map<Section, List<Feature>> featuresOf(JsonNode it) {
        var features = new EnumMap<Section, List<Feature>>(Section.class);
        features.put(
                Section.TRAITS,
                it.path("traits")
                        .valueStream()
                        .filter(trait -> !LEGENDARY
                                .matcher(trait.path("name").asString())
                                .find())
                        .map(OpenMonster::featureOf)
                        .toList());
        put(features, Section.ACTIONS, it, "ACTION");
        put(features, Section.BONUS_ACTIONS, it, "BONUS_ACTION");
        put(features, Section.REACTIONS, it, "REACTION");
        put(features, Section.LEGENDARY_ACTIONS, it, "LEGENDARY_ACTION");
        return features;
    }

    private static void put(Map<Section, List<Feature>> features, Section section, JsonNode it, String type) {
        features.put(
                section,
                it.path("actions")
                        .valueStream()
                        .filter(action -> type.equals(action.path("action_type").asString()))
                        .sorted(Comparator.comparingInt(
                                action -> action.path("order_in_statblock").asInt()))
                        .map(OpenMonster::featureOf)
                        .toList());
    }

    private static Feature featureOf(JsonNode it) {
        var written = it.path("name").asString();
        var text = EnglishText.withSpells(EnglishText.clean(it.path("desc").asString("")));
        if (text.isEmpty() || written.length() > MAX_NAME_LENGTH) {
            // The whole sentence is where its name should be.
            return new Feature(
                    FIRST_WORDS
                            .matcher(written)
                            .results()
                            .findFirst()
                            .orElseThrow()
                            .group(),
                    Optional.empty(),
                    (written + "\n\n" + text).strip());
        }
        var name = RECHARGE.matcher(DAILY.matcher(written).replaceAll("")).replaceAll("");
        return new Feature(
                AFTER_REST.matcher(name).replaceAll("") + only(it, written),
                usesOf(it.path("usage_limits")).or(() -> usesIn(written)),
                text);
    }

    private static String only(JsonNode it, String written) {
        var cost = it.path("legendary_action_cost").asInt(1);
        var form = it.path("limited_to_form").asString("");
        return (cost > 1 && !written.contains("Costs") ? " (Costs " + cost + " Actions)" : "")
                + (form.isEmpty() ? "" : " (" + form + ")");
    }

    private static Optional<Uses> usesOf(JsonNode usage) {
        var number = usage.path("param").asInt(1);
        return switch (usage.path("type").asString("")) {
            case "PER_DAY" -> Optional.of(daily(number));
            case "RECHARGE_ON_ROLL" -> Optional.of(recharging(number));
            default -> Optional.empty();
        };
    }

    private static Optional<Uses> usesIn(String name) {
        return number(DAILY, name)
                .map(OpenMonster::daily)
                .or(() -> number(RECHARGE, name).map(OpenMonster::recharging))
                .or(() -> AFTER_REST.matcher(name).find()
                        ? Optional.of(new Uses(UsesPer.REST, 1, Optional.empty(), Optional.empty()))
                        : Optional.empty());
    }

    private static Optional<Integer> number(Pattern pattern, String text) {
        return pattern.matcher(text).results().findFirst().map(found -> Integer.parseInt(found.group(1)));
    }

    private static Uses daily(int times) {
        return new Uses(UsesPer.DAY, times, Optional.empty(), Optional.empty());
    }

    private static Uses recharging(int from) {
        return new Uses(UsesPer.RECHARGE, 1, Optional.empty(), Optional.of(from));
    }

    private static Optional<LegendaryUses> legendaryOf(JsonNode it) {
        var hasAny = it.path("actions")
                .valueStream()
                .anyMatch(action ->
                        "LEGENDARY_ACTION".equals(action.path("action_type").asString()));
        if (!hasAny) {
            return Optional.empty();
        }
        var times = it.path("traits")
                .valueStream()
                .flatMap(trait -> number(LEGENDARY, trait.path("name").asString()).stream())
                .findFirst()
                .orElse(USUAL_LEGENDARY_ACTIONS);
        return Optional.of(new LegendaryUses(times, times));
    }
}
