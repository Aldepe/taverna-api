package io.github.aldepe.taverna.catalogue.infrastructure.source;

import io.github.aldepe.taverna.catalogue.domain.Equipment;
import io.github.aldepe.taverna.catalogue.domain.Equipment.Fact;
import io.github.aldepe.taverna.catalogue.domain.EquipmentCategory;
import io.github.aldepe.taverna.catalogue.domain.MagicItem;
import io.github.aldepe.taverna.catalogue.domain.MagicItemCategory;
import io.github.aldepe.taverna.catalogue.domain.Rarity;
import io.github.aldepe.taverna.catalogue.domain.Rule;
import io.github.aldepe.taverna.catalogue.domain.RuleFamily;
import io.github.aldepe.taverna.catalogue.domain.Spell;
import io.github.aldepe.taverna.catalogue.domain.SpellSchool;
import io.github.aldepe.taverna.rulebook.CharacterClass;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import tools.jackson.databind.JsonNode;

/** Turns the spells and the things of the public API into the ones of the catalogue. */
final class EnglishThings {

    private static final String NAME = "name";
    private static final String INDEX = "index";

    private static final Map<String, EquipmentCategory> CATEGORIES = Map.of(
            "simple-melee-weapons", EquipmentCategory.SIMPLE_MELEE,
            "simple-ranged-weapons", EquipmentCategory.SIMPLE_RANGED,
            "martial-melee-weapons", EquipmentCategory.MARTIAL_MELEE,
            "martial-ranged-weapons", EquipmentCategory.MARTIAL_RANGED,
            "light-armor", EquipmentCategory.LIGHT_ARMOR,
            "medium-armor", EquipmentCategory.MEDIUM_ARMOR,
            "heavy-armor", EquipmentCategory.HEAVY_ARMOR,
            "shields", EquipmentCategory.SHIELD,
            "artisans-tools", EquipmentCategory.ARTISAN_TOOL,
            "other-tools", EquipmentCategory.OTHER_TOOL);

    private static final Map<String, MagicItemCategory> ITEMS = Map.of(
            "armor", MagicItemCategory.ARMOR,
            "shields", MagicItemCategory.ARMOR,
            "potions", MagicItemCategory.POTION,
            "rings", MagicItemCategory.RING,
            "rods", MagicItemCategory.ROD,
            "scrolls", MagicItemCategory.SCROLL,
            "staffs", MagicItemCategory.STAFF,
            "wands", MagicItemCategory.WAND,
            "weapons", MagicItemCategory.WEAPON,
            "ammunition", MagicItemCategory.WEAPON);

    private static final Set<String> RARITIES =
            Stream.of(Rarity.values()).map(Enum::name).collect(Collectors.toSet());

    private EnglishThings() {}

    static Spell spell(JsonNode it) {
        var material = it.path("material").asString("");
        var more = it.path("higher_level").asString("");
        return new Spell(
                it.path("level").asInt(),
                SpellSchool.valueOf(it.path("school").path(INDEX).asString().toUpperCase(Locale.ROOT)),
                it.path("classes")
                        .valueStream()
                        .map(each -> CharacterClass.valueOf(
                                each.path(INDEX).asString().toUpperCase(Locale.ROOT)))
                        .toList(),
                it.path("casting_time").asString() + (it.path("ritual").asBoolean() ? " or Ritual" : ""),
                it.path("range").asString(),
                it.path("components").valueStream().map(JsonNode::asString).collect(Collectors.joining(", "))
                        + (material.isEmpty() ? "" : " (" + material + ")"),
                (it.path("concentration").asBoolean() ? "Concentration, " : "")
                        + it.path("duration").asString(),
                it.path("ritual").asBoolean(),
                it.path("concentration").asBoolean(),
                paragraphs(it.path("description").asString())
                        + (more.isEmpty() ? "" : "\n\n**Using a Higher-Level Spell Slot.** " + more),
                Optional.empty());
    }

    static Equipment equipment(JsonNode it) {
        var category = it.path("equipment_categories")
                .valueStream()
                .map(each -> CATEGORIES.get(each.path(INDEX).asString("")))
                .filter(Objects::nonNull)
                .findFirst();
        var facts = new EnumMap<Fact, String>(Fact.class);
        put(facts, Fact.DAMAGE, damage(it.path("damage")));
        put(facts, Fact.PROPERTIES, names(it.path("properties")));
        put(facts, Fact.MASTERY, it.path("mastery").path(NAME).asString(""));
        put(facts, Fact.ARMOR_CLASS, armorClass(it.path("armor_class")));
        put(
                facts,
                Fact.STRENGTH,
                it.path("str_minimum").asInt(0) == 0
                        ? ""
                        : "Str " + it.path("str_minimum").asInt());
        put(facts, Fact.STEALTH, it.path("stealth_disadvantage").asBoolean(false) ? "Disadvantage" : "");
        put(facts, Fact.DONNING, it.path("don_time").asString(""));
        put(facts, Fact.ABILITY, it.path("ability").path(NAME).asString(""));
        put(facts, Fact.USE, names(it.path("utilize")));
        put(facts, Fact.CRAFT, names(it.path("craft")));
        var weight = it.path("weight").asString("");
        return new Equipment(
                category.orElse(EquipmentCategory.GEAR),
                (it.path("cost").path("quantity").asString("") + " "
                                + it.path("cost").path("unit").asString(""))
                        .strip(),
                weight.isEmpty() ? "" : weight + " lb.",
                facts,
                texts(it.path("description")));
    }

    private static void put(Map<Fact, String> facts, Fact fact, String text) {
        if (!text.isBlank()) {
            facts.put(fact, text);
        }
    }

    private static String damage(JsonNode damage) {
        return (damage.path("damage_dice").asString("") + " "
                        + damage.path("damage_type").path(NAME).asString(""))
                .strip();
    }

    private static String armorClass(JsonNode armor) {
        if (armor.isMissingNode()) {
            return "";
        }
        var most = armor.path("max_bonus").asInt(0);
        return armor.path("base").asString("")
                + (armor.path("dex_bonus").asBoolean(false) ? " + Dex modifier" : "")
                + (most > 0 ? " (max " + most + ")" : "");
    }

    static MagicItem magicItem(JsonNode it) {
        var rarity = it.path("rarity")
                .path(NAME)
                .asString("")
                .toUpperCase(Locale.ROOT)
                .replace(' ', '_');
        return new MagicItem(
                ITEMS.getOrDefault(it.path("equipment_category").path(INDEX).asString(""), MagicItemCategory.WONDROUS),
                "",
                RARITIES.contains(rarity) ? Rarity.valueOf(rarity) : Rarity.VARIES,
                "",
                it.path("attunement").asBoolean() ? "requires attunement" : "",
                texts(it.path("desc")));
    }

    static Rule condition(JsonNode it) {
        return new Rule(
                RuleFamily.CONDITION,
                "condition",
                paragraphs(it.path("description").asString()));
    }

    private static String names(JsonNode list) {
        return list.valueStream().map(each -> each.path(NAME).asString("")).collect(Collectors.joining(", "));
    }

    /** The rows of a table go one under another, and everything else is a paragraph. */
    private static String texts(JsonNode list) {
        return list.valueStream()
                .map(JsonNode::asString)
                .reduce((before, next) ->
                        before + (next.startsWith("|") && before.endsWith("|") ? "\n" : "\n\n") + next)
                .orElse("");
    }

    private static String paragraphs(String text) {
        return List.of(text.split("\n")).stream()
                .map(String::strip)
                .filter(line -> !line.isEmpty())
                .collect(Collectors.joining("\n\n"));
    }
}
