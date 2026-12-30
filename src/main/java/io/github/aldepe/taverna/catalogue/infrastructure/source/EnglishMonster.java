package io.github.aldepe.taverna.catalogue.infrastructure.source;

import io.github.aldepe.taverna.catalogue.domain.Ability;
import io.github.aldepe.taverna.catalogue.domain.Challenge;
import io.github.aldepe.taverna.catalogue.domain.Feature;
import io.github.aldepe.taverna.catalogue.domain.Monster;
import io.github.aldepe.taverna.catalogue.domain.Monster.Detail;
import io.github.aldepe.taverna.catalogue.domain.Monster.Numbers;
import io.github.aldepe.taverna.catalogue.domain.Monster.Section;
import io.github.aldepe.taverna.catalogue.domain.Monster.Worth;
import io.github.aldepe.taverna.catalogue.domain.MonsterSize;
import io.github.aldepe.taverna.catalogue.domain.MonsterType;
import io.github.aldepe.taverna.catalogue.domain.Score;
import io.github.aldepe.taverna.catalogue.domain.Uses;
import io.github.aldepe.taverna.catalogue.domain.UsesPer;
import io.github.aldepe.taverna.shared.Emblem;
import io.github.aldepe.taverna.shared.Enamel;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import tools.jackson.databind.JsonNode;

/** Turns a monster of the public API into one of the catalogue. */
final class EnglishMonster {

    private static final int AVERAGE = 10;

    private static final Map<Double, String> FRACTIONS = Map.of(0.125, "1/8", 0.25, "1/4", 0.5, "1/2");

    private static final Map<Ability, String> SHORT_NAMES = Map.of(
            Ability.STRENGTH, "str",
            Ability.DEXTERITY, "dex",
            Ability.CONSTITUTION, "con",
            Ability.INTELLIGENCE, "int",
            Ability.WISDOM, "wis",
            Ability.CHARISMA, "cha");

    private EnglishMonster() {}

    static Monster read(JsonNode it) {
        return new Monster(
                MonsterType.valueOf(it.path("type").asString().toUpperCase(Locale.ROOT)),
                Stream.of(it.path("size").asString().split(" or "))
                        .map(size -> MonsterSize.valueOf(size.strip().toUpperCase(Locale.ROOT)))
                        .toList(),
                Optional.empty(),
                it.path("subtype").asString(""),
                it.path("alignment").asString(""),
                // Nobody has chosen a drawing for the ones that arrive like this.
                new Emblem("monster-grasp", Enamel.IRON),
                numbersOf(it),
                scoresOf(it),
                detailsOf(it),
                new Worth(
                        new Challenge(challenge(it.path("challenge_rating").asDouble())),
                        it.path("xp").asInt(),
                        number(it, "xp_in_lair")),
                featuresOf(it),
                Optional.empty());
    }

    private static Numbers numbersOf(JsonNode it) {
        var dexterity = modifier(it.path("dexterity").asInt(AVERAGE));
        return new Numbers(
                it.path("armor_class").path(0).path("value").asInt(),
                number(it, "initiative_bonus").orElse(dexterity),
                it.path("hit_points").asInt(),
                it.path("hit_points_roll").asString("").replaceAll("\\s*([+-])\\s*", " $1 "),
                it.path("speed")
                        .propertyStream()
                        .filter(way -> way.getValue().isString())
                        .map(way -> "walk".equals(way.getKey())
                                ? way.getValue().asString()
                                : way.getKey() + " " + way.getValue().asString())
                        .collect(Collectors.joining(", ")),
                it.path("proficiency_bonus").asInt());
    }

    private static Optional<Integer> number(JsonNode it, String name) {
        return Optional.of(it.path(name)).filter(JsonNode::isNumber).map(JsonNode::asInt);
    }

    private static int modifier(int score) {
        return Math.floorDiv(score - AVERAGE, 2);
    }

    private static String challenge(double rating) {
        return FRACTIONS.getOrDefault(rating, String.valueOf((int) rating));
    }

    private static Map<Ability, Score> scoresOf(JsonNode it) {
        var scores = new EnumMap<Ability, Score>(Ability.class);
        for (var ability : Ability.values()) {
            var score = it.path(ability.name().toLowerCase(Locale.ROOT)).asInt(AVERAGE);
            var save = it.path("proficiencies")
                    .valueStream()
                    .filter(each -> each.path("proficiency")
                            .path("index")
                            .asString("")
                            .equals("saving-throw-" + SHORT_NAMES.get(ability)))
                    .map(each -> each.path("value").asInt())
                    .findFirst();
            scores.put(ability, new Score(score, save.orElse(modifier(score))));
        }
        return scores;
    }

    private static Map<Detail, String> detailsOf(JsonNode it) {
        var details = new EnumMap<Detail, String>(Detail.class);
        details.put(
                Detail.SKILLS,
                it.path("proficiencies")
                        .valueStream()
                        .filter(each -> each.path("proficiency")
                                .path("name")
                                .asString("")
                                .startsWith("Skill: "))
                        .map(each ->
                                each.path("proficiency").path("name").asString().substring("Skill: ".length()) + " +"
                                        + each.path("value").asInt())
                        .collect(Collectors.joining(", ")));
        details.put(Detail.VULNERABILITIES, words(it.path("damage_vulnerabilities")));
        details.put(Detail.RESISTANCES, words(it.path("damage_resistances")));
        details.put(
                Detail.IMMUNITIES,
                Stream.of(words(it.path("damage_immunities")), words(it.path("condition_immunities")))
                        .filter(words -> !words.isEmpty())
                        .collect(Collectors.joining("; ")));
        details.put(
                Detail.SENSES,
                it.path("senses")
                        .propertyStream()
                        .map(sense -> sense.getKey().replace('_', ' ') + " "
                                + sense.getValue().asString())
                        .collect(Collectors.joining(", ")));
        details.put(Detail.LANGUAGES, it.path("languages").asString(""));
        return details;
    }

    /** Some of them are texts, and others have a name inside. */
    private static String words(JsonNode list) {
        return list.valueStream()
                .map(each ->
                        each.isString() ? each.asString() : each.path("name").asString(""))
                .collect(Collectors.joining(", "));
    }

    private static Map<Section, List<Feature>> featuresOf(JsonNode it) {
        return Map.of(
                Section.TRAITS, features(it.path("special_abilities")),
                Section.ACTIONS, features(it.path("actions")),
                Section.BONUS_ACTIONS, features(it.path("bonus_actions")),
                Section.REACTIONS, features(it.path("reactions")),
                Section.LEGENDARY_ACTIONS, features(it.path("legendary_actions")));
    }

    private static List<Feature> features(JsonNode list) {
        return list.valueStream()
                .map(each -> new Feature(
                        each.path("name").asString(),
                        usesOf(each.path("usage")),
                        each.path("desc").asString("")
                                + spellsIn(each.path("spellcasting").path("spells"))))
                .toList();
    }

    private static Optional<Uses> usesOf(JsonNode usage) {
        return switch (usage.path("type").asString("")) {
            case "per day" ->
                Optional.of(new Uses(
                        UsesPer.DAY, usage.path("times").asInt(), number(usage, "times_in_lair"), Optional.empty()));
            case "recharge on roll" ->
                Optional.of(new Uses(UsesPer.RECHARGE, 1, Optional.empty(), number(usage, "min_value")));
            case "recharge after rest" -> Optional.of(new Uses(UsesPer.REST, 1, Optional.empty(), Optional.empty()));
            default -> Optional.empty();
        };
    }

    /** As the document writes them: the ones that it always has, and then the ones that it can cast a few times. */
    private static String spellsIn(JsonNode spells) {
        var byUse = spells.valueStream()
                .collect(Collectors.groupingBy(
                        spell -> spell.path("usage").path("times").asInt(0),
                        TreeMap::new,
                        Collectors.mapping(
                                spell -> "*" + spell.path("name").asString() + "*", Collectors.joining(", "))));
        return byUse.entrySet().stream()
                .map(group -> "\n- **" + (group.getKey() == 0 ? "At Will" : group.getKey() + "/Day Each") + ":** "
                        + group.getValue())
                .collect(Collectors.joining("", byUse.isEmpty() ? "" : "\n", ""));
    }
}
