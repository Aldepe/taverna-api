package io.github.aldepe.taverna.catalogue.infrastructure.source;

import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.Amount;
import io.github.aldepe.taverna.rulebook.Change;
import io.github.aldepe.taverna.rulebook.Change.Degree;
import io.github.aldepe.taverna.rulebook.Change.Field;
import io.github.aldepe.taverna.rulebook.Change.Grade;
import io.github.aldepe.taverna.rulebook.Change.On;
import io.github.aldepe.taverna.rulebook.Change.Sense;
import io.github.aldepe.taverna.rulebook.Change.Target;
import io.github.aldepe.taverna.rulebook.Change.When;
import io.github.aldepe.taverna.rulebook.Choice;
import io.github.aldepe.taverna.rulebook.Choice.Of;
import io.github.aldepe.taverna.rulebook.Rest;
import io.github.aldepe.taverna.rulebook.Skill;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * What a text in English says in words, for the calculations. It only knows the sentences that all the books repeat. The
 * others are still there for whoever reads them, and any number of a character can be changed by hand.
 */
final class EnglishRules {

    static final double FOOT = 0.3;

    private static final String ABILITY = "(Strength|Dexterity|Constitution|Intelligence|Wis(?:dom|don)|Charisma)";
    private static final String SKILL =
            Stream.of(Skill.values()).map(EnglishRules::wordsOf).collect(Collectors.joining("|", "(?:", ")"));
    private static final String SKILLS = SKILL + "(?:(?:, |,? and |,? or |, and |, or )" + SKILL + ")*";
    private static final String HOW_MANY = "(one|two|three|four)";

    private static final Pattern SENTENCE = Pattern.compile("\\n+(?:- )?|(?<=[.!:])\\s+|\\|");

    /** What only happens sometimes is not in the numbers. */
    private static final Pattern SOMETIMES = Pattern.compile(
            "\\b(?:when|while|until|if|instead|whenever|for \\d+ (?:minutes?|rounds?|hours?)|as an? |during|the target|"
                    + "target|creatures?|allies|ally|once)\\b",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern RAISE = insensitive("\\byour " + ABILITY + "(?: or (?:your )?" + ABILITY
            + ")? scores?(?: increases?)? by (\\d)|\\beither your " + ABILITY + " or (?:your )?" + ABILITY
            + " scores? by (\\d)");
    private static final Pattern RAISE_ANY = insensitive(
            "\\b(one|an|two|choose one)(?: different)? ability scores?(?: of your choice)?[^.]*? increases? by (\\d)");
    private static final Pattern SKILLED = insensitive("proficien(?:cy|t) (?:in|with) (?:the )?(" + SKILLS + ")\\b");
    private static final Pattern SOME_SKILLS =
            insensitive(HOW_MANY + " of the following skills?(?: of your choice)?: (" + SKILLS + ")");
    private static final Pattern ANY_SKILLS = insensitive("proficien(?:cy|t) (?:in|with) " + HOW_MANY
            + " (skills?|tools?)( or tools?)?" + "(?: of your choice)?(?: and " + HOW_MANY + " tools?)?");
    private static final Pattern RESISTANT =
            insensitive("\\bresistan(?:ce|t) (?:to|against) ([a-z, ]+?) damage(?:,? and (?:to )?([a-z]+) damage)?");
    private static final Pattern IN_THE_DARK = insensitive(
            "(?:within|range of|out to|to) (\\d+) (?:feet|foot|ft)|darkvision[^.]*? (\\d+)[- ](?:feet|foot)");
    private static final Pattern FASTER =
            insensitive("^(?:in addition, )?your (?:base )?(?:walking )?speed increases by (\\d+) (?:feet|foot)");
    private static final Pattern TOUGHER =
            insensitive("hit point maximum increases by (\\d+),? and (?:it )?increases by \\1 (?:more |again )?"
                    + "(?:whenever|every time|each time) you gain a level");
    private static final Pattern MUCH_TOUGHER = insensitive("number of hit points equal to twice your level");
    private static final Pattern QUICKER =
            insensitive("(?:initiative[^.]*? \\+(\\d+) bonus|\\+(\\d+) bonus to initiative)");
    private static final Pattern AGAINST_DEATH = insensitive("advantage on death saving throws");
    private static final Pattern READY = insensitive("you have advantage on initiative (?:rolls|checks)\\b");
    private static final Pattern TWICE = insensitive("attack twice,? instead of once");
    private static final Pattern ARMOR =
            insensitive("\\b(light|medium|heavy)(?: and (medium|heavy))? armor|\\b(shields)\\b");

    private static final Pattern A_FEW_TIMES = insensitive("(?:a )?number of times equal to (?:(twice|half) )?your "
            + "(?:(proficiency bonus)|" + ABILITY + " modifier)(?:[^.]*?minimum of (one|once|\\d))?");
    private static final Pattern SO_MANY_TIMES =
            insensitive("(?:use (?:this|either|the)[^.]*?|do so) (twice|two times|three times|four times)\\b");
    private static final Pattern NOT_AGAIN = insensitive("(?:can't|cannot|can’t)[^.]*?\\bagain until (?:after )?"
            + "you(?: next)? (?:finish|complete|take|have finished) a (short|long)(?: or (?:a )?(?:short|long))? rest");
    private static final Pattern COMES_BACK = insensitive(
            "(?:regain|recover)[^.]*?(?:uses?|expended|them|ability)[^.]*?(short|long)(?: or (?:a )?(?:short|long))? rest");

    private static final Map<String, Integer> NUMBERS = Map.of(
            "one",
            1,
            "an",
            1,
            "choose one",
            1,
            "two",
            2,
            "twice",
            2,
            "two times",
            2,
            "three",
            3,
            "three times",
            3,
            "four",
            4,
            "four times",
            4);

    /** Only one of these things happens, and nobody has said which. */
    private static final Pattern ONE_OF_THEM = insensitive(
            "(?:choose|select|gain|following) (?:one|an option)[^.]*? (?:of the following|following|below|options)|one of the following (?:benefits|options|effects|forms|elements)|following (?:benefits|options|effects)(?: of|,? depending)[^.]*? choice");

    /** The kinds of damage are words of the sheet, and the sheet is in Spanish. */
    private static final Map<String, String> DAMAGE = Map.ofEntries(
            Map.entry("acid", "ácido"),
            Map.entry("bludgeoning", "contundente"),
            Map.entry("cold", "frío"),
            Map.entry("fire", "fuego"),
            Map.entry("force", "fuerza"),
            Map.entry("lightning", "relámpago"),
            Map.entry("necrotic", "necrótico"),
            Map.entry("piercing", "perforante"),
            Map.entry("poison", "veneno"),
            Map.entry("psychic", "psíquico"),
            Map.entry("radiant", "radiante"),
            Map.entry("slashing", "cortante"),
            Map.entry("thunder", "trueno"));

    private EnglishRules() {}

    private static Pattern insensitive(String pattern) {
        return Pattern.compile(pattern, Pattern.CASE_INSENSITIVE);
    }

    private static String wordsOf(Enum<?> one) {
        return one.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    static Ability ability(String word) {
        return word.toLowerCase(Locale.ROOT).startsWith("wis")
                ? Ability.WISDOM
                : Ability.valueOf(word.toUpperCase(Locale.ROOT));
    }

    /** The damage of a spell or a resistance, in the language of the sheet. */
    static Optional<String> damage(String word) {
        return Optional.ofNullable(DAMAGE.get(word.strip().toLowerCase(Locale.ROOT)));
    }

    static List<Skill> skillsIn(String text) {
        return Pattern.compile("\\b" + SKILL + "\\b", Pattern.CASE_INSENSITIVE)
                .matcher(text)
                .results()
                .map(found ->
                        Skill.valueOf(found.group().toUpperCase(Locale.ROOT).replace(' ', '_')))
                .distinct()
                .toList();
    }

    static Choice choose(String key, Of of, int amount, int level, List<? extends Enum<?>> which) {
        return new Choice(
                key,
                of,
                new Amount.Fixed(amount),
                level,
                which.stream().map(Enum::name).toList(),
                false,
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Choice.USUAL_MOST,
                List.of());
    }

    /** What goes up by itself. */
    static List<Change> raises(String text, int level) {
        return raisesIn(text)
                .filter(found -> found.others().isEmpty())
                .<Change>map(found -> new Change.Raise(level, found.ability(), found.by(), Choice.USUAL_MOST))
                .toList();
    }

    /** Where somebody has to say which ability goes up. */
    static List<Choice> chosenRaises(String text, int level) {
        var some = new ArrayList<Choice>();
        raisesIn(text)
                .filter(found -> !found.others().isEmpty())
                .forEach(found ->
                        some.add(choose("aumento-" + (some.size() + 1), Of.INCREASE, found.by(), level, found.all())));
        RAISE_ANY.matcher(text).results().forEach(found -> {
            var points = NUMBERS.get(found.group(1).toLowerCase(Locale.ROOT)) * Integer.parseInt(found.group(2));
            some.add(choose("aumento-" + (some.size() + 1), Of.INCREASE, points, level, List.<Ability>of()));
        });
        return some;
    }

    private record Raised(Ability ability, List<Ability> others, int by) {

        List<Ability> all() {
            return Stream.concat(Stream.of(ability), others.stream()).toList();
        }
    }

    private static Stream<Raised> raisesIn(String text) {
        return RAISE.matcher(text).results().map(found -> {
            var first = found.group(1) == null ? 4 : 1;
            var other = Optional.ofNullable(found.group(first + 1)).map(EnglishRules::ability);
            return new Raised(
                    ability(found.group(first)), other.stream().toList(), Integer.parseInt(found.group(first + 2)));
        });
    }

    /** Everything else that a feature changes all the time, and what has to be counted because it is spent. */
    static List<Change> changes(String name, String text, int level) {
        var some = new ArrayList<Change>();
        if (ONE_OF_THEM.matcher(text).find()) {
            return some;
        }
        for (var sentence : SENTENCE.split(text)) {
            if (!SOMETIMES.matcher(sentence).find()) {
                addProficiencies(some, sentence, level);
                addDefences(some, sentence, level);
                number(FASTER, sentence)
                        .ifPresent(feet -> some.add(new Change.Bonus(
                                level, Target.SPEED, new Amount.Fixed(feet * FOOT), When.ALWAYS, List.of())));
                if (AGAINST_DEATH.matcher(sentence).find()) {
                    some.add(new Change.Edge(level, On.DEATH, List.of()));
                }
                if (READY.matcher(sentence).find()) {
                    some.add(new Change.Edge(level, On.INITIATIVE, List.of()));
                }
            }
        }
        number(QUICKER, text)
                .ifPresent(more -> some.add(
                        new Change.Bonus(level, Target.INITIATIVE, new Amount.Fixed(more), When.ALWAYS, List.of())));
        number(TOUGHER, text)
                .or(() -> MUCH_TOUGHER.matcher(text).find() ? Optional.of(2) : Optional.empty())
                .ifPresent(points -> some.add(new Change.Bonus(
                        level, Target.HIT_POINTS, new Amount.PerLevel(points), When.ALWAYS, List.of())));
        if (TWICE.matcher(text).find()) {
            some.add(new Change.Attacks(level, 2));
        }
        if (name.toLowerCase(Locale.ROOT).contains("darkvision")) {
            number(IN_THE_DARK, text)
                    .ifPresent(feet -> some.add(new Change.Senses(level, Sense.DARKVISION, feet * FOOT)));
        }
        uses(name, text, level).ifPresent(some::add);
        return some;
    }

    private static void addProficiencies(List<Change> some, String sentence, int level) {
        SKILLED.matcher(sentence)
                .results()
                .forEach(found -> some.add(new Change.Proficiency(
                        level,
                        Field.SKILL,
                        skillsIn(found.group(1)).stream().map(Enum::name).toList(),
                        Grade.PROFICIENT)));
        if (sentence.contains("proficien")) {
            var armor = ARMOR.matcher(sentence)
                    .results()
                    .flatMap(found -> Stream.of(found.group(1), found.group(2), found.group(3)))
                    .filter(word -> word != null)
                    .map(word -> "shields".equalsIgnoreCase(word) ? "SHIELD" : word.toUpperCase(Locale.ROOT))
                    .toList();
            if (!armor.isEmpty()) {
                some.add(new Change.Proficiency(level, Field.ARMOR, armor, Grade.PROFICIENT));
            }
        }
    }

    private static void addDefences(List<Change> some, String sentence, int level) {
        var against = RESISTANT
                .matcher(sentence)
                .results()
                .flatMap(found ->
                        Stream.of(found.group(1).split(",? and |, | or ")).flatMap(word -> damage(word).stream()))
                .toList();
        var more = RESISTANT
                .matcher(sentence)
                .results()
                .flatMap(found -> Stream.ofNullable(found.group(2)).flatMap(word -> damage(word).stream()))
                .toList();
        var all = Stream.concat(against.stream(), more.stream()).distinct().toList();
        if (!all.isEmpty()) {
            some.add(new Change.Defence(level, Degree.RESISTANCE, all));
        }
    }

    /** What the player has to choose about their skills. */
    static List<Choice> choices(String text, int level) {
        var some = new ArrayList<Choice>();
        SOME_SKILLS
                .matcher(text)
                .results()
                .forEach(found -> some.add(choose(
                        "habilidad-" + (some.size() + 1),
                        Of.SKILL,
                        amount(found, 1),
                        level,
                        skillsIn(found.group(2)))));
        for (var sentence : SENTENCE.split(text)) {
            if (!SOMETIMES.matcher(sentence).find()) {
                ANY_SKILLS.matcher(sentence).results().forEach(found -> {
                    var isATool = found.group(2).startsWith("tool");
                    var of = isATool ? Of.TOOL : found.group(3) == null ? Of.SKILL : Of.SKILL_OR_TOOL;
                    some.add(choose("competencia-" + (some.size() + 1), of, amount(found, 1), level, List.<Skill>of()));
                    if (found.group(4) != null) {
                        some.add(choose(
                                "competencia-" + (some.size() + 1),
                                Of.TOOL,
                                amount(found, 4),
                                level,
                                List.<Skill>of()));
                    }
                });
            }
        }
        return some;
    }

    private static int amount(MatchResult found, int group) {
        return NUMBERS.get(found.group(group).toLowerCase(Locale.ROOT));
    }

    private static Optional<Change> uses(String name, String text, int level) {
        if (NOT_AGAIN.matcher(text).results().count() > 1) {
            // They are several things, and each one is spent by itself.
            return Optional.empty();
        }
        var never = NOT_AGAIN.matcher(text).results().findFirst();
        var back = COMES_BACK.matcher(text).results().findFirst();
        var rest = never.or(() -> back).map(found -> restIn(found.group(1), found.group()));
        var times = timesIn(text).or(() -> never.map(found -> Amount.ONE));
        return rest.flatMap(comeback ->
                times.map(amount -> new Change.Uses(level, name, amount, comeback, 0, false, Optional.empty())));
    }

    /** "A short or long rest" is a short one. */
    private static Rest restIn(String first, String sentence) {
        return "short".equalsIgnoreCase(first)
                        || sentence.toLowerCase(Locale.ROOT).contains("long or short")
                ? Rest.SHORT
                : Rest.LONG;
    }

    private static Optional<Amount> timesIn(String text) {
        var several = A_FEW_TIMES.matcher(text).results().findFirst();
        if (several.isPresent()) {
            var found = several.get();
            // There is no way of saying half of it, or twice, so the player sees the number and changes it.
            if (found.group(2) != null) {
                return Optional.of(new Amount.OfProficiency());
            }
            return Optional.of(new Amount.OfAbility(ability(found.group(3)), 1));
        }
        return SO_MANY_TIMES
                .matcher(text)
                .results()
                .findFirst()
                .map(found -> new Amount.Fixed(NUMBERS.get(found.group(1).toLowerCase(Locale.ROOT))));
    }

    private static Optional<Integer> number(Pattern pattern, String text) {
        return pattern.matcher(text)
                .results()
                .findFirst()
                .flatMap(found -> IntStream.rangeClosed(1, found.groupCount())
                        .mapToObj(found::group)
                        .filter(group -> group != null)
                        .findFirst())
                .map(Integer::parseInt);
    }
}
