package io.github.aldepe.taverna.catalogue.infrastructure.source;

import io.github.aldepe.taverna.catalogue.domain.MagicItem;
import io.github.aldepe.taverna.catalogue.domain.MagicItemCategory;
import io.github.aldepe.taverna.catalogue.domain.Rarity;
import io.github.aldepe.taverna.catalogue.domain.Spell;
import io.github.aldepe.taverna.catalogue.domain.SpellSchool;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.CharacterClass;
import io.github.aldepe.taverna.rulebook.RollRule.Purpose;
import io.github.aldepe.taverna.rulebook.SpellDeed;
import io.github.aldepe.taverna.rulebook.SpellDeed.Attack;
import io.github.aldepe.taverna.rulebook.SpellDeed.SpellRoll;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import tools.jackson.databind.JsonNode;

/** Turns the spells and the magic items of the open books into the ones of the catalogue. */
final class OpenThings {

    private static final Map<String, CharacterClass> CLASSES = Stream.of(CharacterClass.values())
            .collect(Collectors.toMap(it -> it.name().toLowerCase(Locale.ROOT), it -> it));

    private static final Map<String, MagicItemCategory> ITEMS = Map.of(
            "ammunition", MagicItemCategory.WEAPON,
            "armor", MagicItemCategory.ARMOR,
            "potion", MagicItemCategory.POTION,
            "ring", MagicItemCategory.RING,
            "rod", MagicItemCategory.ROD,
            "scroll", MagicItemCategory.SCROLL,
            "shield", MagicItemCategory.ARMOR,
            "staff", MagicItemCategory.STAFF,
            "wand", MagicItemCategory.WAND,
            "weapon", MagicItemCategory.WEAPON);

    private static final Pattern MINUTES = Pattern.compile("^(\\d+)(\\p{L}+)$");
    private static final Pattern DICE = Pattern.compile("\\d{1,2}d\\d{1,2}(?: ?\\+ ?\\d{1,3})?");
    private static final Pattern STRONGER = Pattern.compile(
            "(?:damage|heal\\w*|hit points)[^.]*?\\b(\\d{1,2}d\\d{1,2})[^.]*?(?:for (?:each|every)|per)( two| 2|)(?: spell)? slot levels? above",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern MELEE = Pattern.compile("melee spell attack", Pattern.CASE_INSENSITIVE);
    private static final Pattern HALF =
            Pattern.compile("half (?:as much|the|this|that)? ?(?:\\w+ )?damage", Pattern.CASE_INSENSITIVE);
    private static final Pattern WITH_LEVEL = Pattern.compile("(?:5th|higher) levels?", Pattern.CASE_INSENSITIVE);

    private OpenThings() {}

    /** Some books do not say anywhere who can cast their spells. For those, the ones of whoever has the same name. */
    static Spell spell(JsonNode it, List<CharacterClass> usual) {
        var level = it.path("level").asInt();
        var ritual = it.path("ritual").asBoolean(false);
        var concentration = it.path("concentration").asBoolean(false);
        var more = EnglishText.clean(it.path("higher_level").asString(""));
        var written = it.path("classes")
                .valueStream()
                .flatMap(each -> Stream.ofNullable(
                        CLASSES.get(each.path("key").asString().replaceFirst("^.*_", ""))))
                .distinct()
                .toList();
        return new Spell(
                level,
                schoolOf(it.path("school").path("key").asString()),
                written.isEmpty() ? usual : written,
                timeOf(it) + (ritual ? " or Ritual" : ""),
                it.path("range_text").asString("").strip(),
                componentsOf(it),
                (concentration ? "Concentration, up to " : "") + durationOf(it, concentration),
                ritual,
                concentration,
                EnglishText.clean(it.path("desc").asString(""))
                        + (more.isEmpty()
                                ? ""
                                : "\n\n**" + (level == 0 ? "Cantrip Upgrade" : "Using a Higher-Level Spell Slot")
                                        + ".** " + more),
                deedOf(it, level, more));
    }

    /** One of the books calls it in its own way. */
    private static SpellSchool schoolOf(String key) {
        return "transformation".equals(key)
                ? SpellSchool.TRANSMUTATION
                : SpellSchool.valueOf(key.toUpperCase(Locale.ROOT));
    }

    private static String timeOf(JsonNode it) {
        var time = it.path("casting_time").asString();
        var reason = it.path("reaction_condition").asString("");
        return switch (time) {
            case "action" -> "Action";
            case "bonus-action" -> "Bonus Action";
            case "reaction" -> "Reaction" + (reason.isEmpty() ? "" : ", " + reason);
            case "round", "turn" -> "1 " + time;
            default -> MINUTES.matcher(time).replaceFirst("$1 $2");
        };
    }

    private static String componentsOf(JsonNode it) {
        var material = it.path("material_specified").asString("").strip();
        return Stream.of("verbal", "somatic", "material")
                        .filter(component -> it.path(component).asBoolean(false))
                        .map(component -> component.substring(0, 1).toUpperCase(Locale.ROOT))
                        .collect(Collectors.joining(", "))
                + (material.isEmpty() ? "" : " (" + material + ")");
    }

    private static String durationOf(JsonNode it, boolean concentration) {
        var duration = it.path("duration").asString("").strip().replaceFirst("^(?i)(?:concentration, )?up to ", "");
        return concentration || duration.isEmpty()
                ? duration
                : Character.toUpperCase(duration.charAt(0)) + duration.substring(1);
    }

    private static Optional<SpellDeed> deedOf(JsonNode it, int level, String more) {
        var save = Optional.of(it.path("saving_throw_ability").asString(""))
                .filter(name -> !name.isBlank())
                .map(name -> Ability.valueOf(name.toUpperCase(Locale.ROOT)));
        var attack = it.path("attack_roll").asBoolean(false)
                ? Optional.of(MELEE.matcher(it.path("desc").asString("")).find() ? Attack.MELEE : Attack.RANGED)
                : Optional.<Attack>empty();
        var stronger = STRONGER.matcher(more).results().findFirst();
        var rolls = Stream.of(it.path("damage_roll").asString(""))
                .filter(dice -> DICE.matcher(dice).matches())
                .map(dice -> new SpellRoll(
                        dice.replaceAll("\\s", ""),
                        false,
                        it.path("damage_types")
                                .valueStream()
                                .flatMap(type -> EnglishRules.damage(type.asString("")).stream())
                                .collect(Collectors.joining(" o ")),
                        Purpose.DAMAGE,
                        stronger.map(found -> found.group(1)).orElse(""),
                        stronger.filter(found -> !found.group(2).isBlank()).isPresent() ? 2 : 1))
                .toList();
        if (save.isEmpty() && attack.isEmpty() && rolls.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new SpellDeed(
                attack,
                save,
                HALF.matcher(it.path("desc").asString("")).find(),
                rolls,
                level == 0 && WITH_LEVEL.matcher(more).find()));
    }

    static MagicItem magicItem(JsonNode it) {
        var who = it.path("attunement_detail").asString("").strip();
        return new MagicItem(
                ITEMS.getOrDefault(it.path("category").path("key").asString(""), MagicItemCategory.WONDROUS),
                it.path("weapon")
                        .path("name")
                        .asString(it.path("armor").path("name").asString("")),
                Rarity.valueOf(it.path("rarity")
                        .path("key")
                        .asString("varies")
                        .toUpperCase(Locale.ROOT)
                        .replace('-', '_')),
                "",
                it.path("requires_attunement").asBoolean(false) ? ("requires attunement " + who).strip() : "",
                EnglishText.clean(it.path("desc").asString("")));
    }
}
