package io.github.aldepe.taverna.catalogue.domain;

import io.github.aldepe.taverna.catalogue.domain.Equipment.Fact;
import io.github.aldepe.taverna.rulebook.Armor;
import io.github.aldepe.taverna.rulebook.Armor.ArmorKind;
import io.github.aldepe.taverna.rulebook.Skill;
import io.github.aldepe.taverna.rulebook.Weapon;
import io.github.aldepe.taverna.rulebook.Weapon.Property;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * The books say what a weapon or an armour does in words, such as "11 + modificador por Des (máx. 2)". This is what the
 * calculations need out of them, in both languages.
 */
final class WrittenFacts {

    private static final Pattern NUMBER = Pattern.compile("(?<!\\d)\\d{1,4}(?!\\d)");
    private static final Pattern MOST =
            Pattern.compile("(?:máx\\.|max\\.?) (\\d{1,3})(?!\\d)", Pattern.CASE_INSENSITIVE);
    private static final Pattern DAMAGE = Pattern.compile("^(\\d{1,3}(?:d\\d{1,3})?)(?!\\d)\\s*(.*)$");
    private static final Pattern WITH_TWO_HANDS =
            Pattern.compile("(?:versátil|versatile) \\((\\d{1,3}d\\d{1,3})\\)", Pattern.CASE_INSENSITIVE);
    private static final Pattern RANGE =
            Pattern.compile("\\((?:alcance|range) ([\\d,]{1,9}/[\\d,]{1,9})", Pattern.CASE_INSENSITIVE);
    private static final Pattern WEIGHT = Pattern.compile("^(\\d{1,6}(?:[.,]\\d{1,3})?) (kg|g|lb)");
    private static final Pattern IN_THE_DARK = Pattern.compile(
            "(?:visión en la oscuridad|visión ciega|visión verdadera|darkvision|blindsight|truesight)"
                    + "\\s+(\\d+(?:,\\d+)?) (m|ft)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final double FOOT = 0.3;
    private static final double POUND = 0.5;
    private static final double GRAM = 0.001;

    /** How each one begins, because in Spanish the end changes with the weapon. */
    private static final Map<Property, Pattern> PROPERTIES = Map.of(
            Property.AMMUNITION, begins("munición|ammunition"),
            Property.FINESSE, begins("sutil|finesse"),
            Property.HEAVY, begins("pesad[ao]|heavy"),
            Property.LIGHT, begins("liger[ao]|light"),
            Property.LOADING, begins("recarga|loading"),
            Property.REACH, begins("gran alcance|reach"),
            Property.THROWN, begins("arrojadiz[ao]|thrown"),
            Property.TWO_HANDED, begins("a dos manos|two-handed"),
            Property.VERSATILE, begins("versátil|versatile"));

    private static final Map<EquipmentCategory, ArmorKind> ARMOR = Map.of(
            EquipmentCategory.LIGHT_ARMOR, ArmorKind.LIGHT,
            EquipmentCategory.MEDIUM_ARMOR, ArmorKind.MEDIUM,
            EquipmentCategory.HEAVY_ARMOR, ArmorKind.HEAVY,
            EquipmentCategory.SHIELD, ArmorKind.SHIELD);

    private static final Pattern SKILL = Pattern.compile("(\\p{L}[\\p{L} ]*?) ([+-]\\d{1,3})(?!\\d)");

    private static final Map<String, Skill> IN_SPANISH = Map.ofEntries(
            Map.entry("acrobacias", Skill.ACROBATICS),
            Map.entry("conocimiento arcano", Skill.ARCANA),
            Map.entry("atletismo", Skill.ATHLETICS),
            Map.entry("engaño", Skill.DECEPTION),
            Map.entry("historia", Skill.HISTORY),
            Map.entry("interpretación", Skill.PERFORMANCE),
            Map.entry("intimidación", Skill.INTIMIDATION),
            Map.entry("investigación", Skill.INVESTIGATION),
            Map.entry("juego de manos", Skill.SLEIGHT_OF_HAND),
            Map.entry("medicina", Skill.MEDICINE),
            Map.entry("naturaleza", Skill.NATURE),
            Map.entry("percepción", Skill.PERCEPTION),
            Map.entry("perspicacia", Skill.INSIGHT),
            Map.entry("persuasión", Skill.PERSUASION),
            Map.entry("religión", Skill.RELIGION),
            Map.entry("sigilo", Skill.STEALTH),
            Map.entry("supervivencia", Skill.SURVIVAL),
            Map.entry("trato con animales", Skill.ANIMAL_HANDLING));

    private static final Map<String, Skill> SKILLS = new HashMap<>(IN_SPANISH);

    static {
        for (var skill : Skill.values()) {
            SKILLS.put(skill.name().toLowerCase(Locale.ROOT).replace('_', ' '), skill);
        }
    }

    private WrittenFacts() {}

    /** The furthest of the ways in which something sees without light, in metres. */
    static double sightInTheDark(String senses) {
        return IN_THE_DARK
                .matcher(senses)
                .results()
                .mapToDouble(found ->
                        Double.parseDouble(found.group(1).replace(',', '.')) * ("m".equals(found.group(2)) ? 1 : FOOT))
                .max()
                .orElse(0);
    }

    private static Pattern begins(String names) {
        return Pattern.compile(
                "(?:^|, )(?:" + names + ")\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS);
    }

    static Optional<Weapon> weapon(EquipmentCategory category, Map<Fact, String> facts) {
        var martial = category == EquipmentCategory.MARTIAL_MELEE || category == EquipmentCategory.MARTIAL_RANGED;
        var ranged = category == EquipmentCategory.SIMPLE_RANGED || category == EquipmentCategory.MARTIAL_RANGED;
        if (!martial && !ranged && category != EquipmentCategory.SIMPLE_MELEE) {
            return Optional.empty();
        }
        var properties = facts.getOrDefault(Fact.PROPERTIES, "");
        return DAMAGE.matcher(facts.getOrDefault(Fact.DAMAGE, ""))
                .results()
                .findFirst()
                .map(damage -> new Weapon(
                        martial,
                        ranged,
                        damage.group(1),
                        damage.group(2),
                        in(properties),
                        first(WITH_TWO_HANDS, properties),
                        first(RANGE, properties),
                        facts.getOrDefault(Fact.MASTERY, "")));
    }

    private static Set<Property> in(String text) {
        var some = EnumSet.noneOf(Property.class);
        PROPERTIES.forEach((property, name) -> {
            if (name.matcher(text).find()) {
                some.add(property);
            }
        });
        return some;
    }

    private static String first(Pattern pattern, String text) {
        return pattern.matcher(text)
                .results()
                .map(found -> found.group(1))
                .findFirst()
                .orElse("");
    }

    static Optional<Armor> armor(EquipmentCategory category, Map<Fact, String> facts) {
        return Optional.ofNullable(ARMOR.get(category)).map(kind -> {
            var text = facts.getOrDefault(Fact.ARMOR_CLASS, "");
            return new Armor(
                    kind,
                    number(text),
                    mostDexterity(kind, text),
                    number(facts.getOrDefault(Fact.STRENGTH, "")),
                    facts.containsKey(Fact.STEALTH));
        });
    }

    private static Optional<Integer> mostDexterity(ArmorKind kind, String text) {
        return switch (kind) {
            case HEAVY, SHIELD -> Optional.of(0);
            case LIGHT -> Optional.empty();
            case MEDIUM -> MOST.matcher(text).results().findFirst().map(found -> Integer.parseInt(found.group(1)));
        };
    }

    private static int number(String text) {
        return NUMBER.matcher(text)
                .results()
                .findFirst()
                .map(MatchResult::group)
                .map(Integer::parseInt)
                .orElse(0);
    }

    /** From "Percepción +5, Sigilo +7", also in English. */
    static Map<Skill, Integer> skills(String text) {
        var some = new EnumMap<Skill, Integer>(Skill.class);
        SKILL.matcher(text)
                .results()
                .forEach(found -> Optional.ofNullable(SKILLS.get(found.group(1).toLowerCase(Locale.ROOT)))
                        .ifPresent(skill -> some.put(skill, Integer.parseInt(found.group(2)))));
        return some;
    }

    /** What is not a weight, such as "variable", weighs nothing. */
    static double kilos(String weight) {
        return WEIGHT.matcher(weight)
                .results()
                .findFirst()
                .map(found -> Double.parseDouble(found.group(1).replace(',', '.')) * kilosOf(found.group(2)))
                .orElse(0.0);
    }

    private static double kilosOf(String unit) {
        return switch (unit) {
            case "g" -> GRAM;
            case "lb" -> POUND;
            default -> 1;
        };
    }
}
