package io.github.aldepe.taverna.heroes.domain;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The tools that a class or a background gives. The books only say them in a sentence, where some of them are already
 * decided and others are left to the player. Kinds is what there is to choose from, and it is empty when it can be
 * anything.
 */
record Toolbox(List<String> known, int toChoose, List<String> kinds) {

    private static final Pattern TO_CHOOSE =
            Pattern.compile("\\b(elige|elección|un tipo|una?|dos|tres|one|two|three|any|choice|either)\\b");
    private static final Pattern NOTHING = Pattern.compile("^(no|none|ningun[ao]?)\\b");
    private static final Pattern NOT_SAID = Pattern.compile("\\s*\\(consulta [^)]*\\)|\\.$");
    /** When there is something to choose between several things, the sentence cannot be cut. */
    private static final Pattern BETWEEN_SEVERAL = Pattern.compile("\\b(or|o|either|choice of)\\b");

    private static final Pattern CUTS = Pattern.compile("\\s*(?:,|\\band\\b|\\by\\b)\\s*");
    private static final Map<String, Pattern> KINDS = kinds("ARTISAN", "artesan|artisan", "GAME", "juego|gaming");
    private static final Map<String, Integer> NUMBERS = Map.of("dos", 2, "two", 2, "tres", 3, "three", 3);

    private static Map<String, Pattern> kinds(String... pairs) {
        var all = new LinkedHashMap<String, Pattern>();
        for (var i = 0; i < pairs.length; i += 2) {
            all.put(pairs[i], Pattern.compile(pairs[i + 1]));
        }
        all.put("INSTRUMENT", Pattern.compile("instrument"));
        all.put("VEHICLE", Pattern.compile("vehícul|vehicle"));
        return all;
    }

    static Toolbox in(String text) {
        var said = NOT_SAID.matcher(text.strip()).replaceAll("").strip();
        if (said.isEmpty() || NOTHING.matcher(said.toLowerCase(Locale.ROOT)).find()) {
            return new Toolbox(List.of(), 0, List.of());
        }
        var known = new ArrayList<String>();
        var kinds = new LinkedHashSet<String>();
        var toChoose = 0;
        for (var part : partsOf(said)) {
            var lower = part.toLowerCase(Locale.ROOT);
            if (TO_CHOOSE.matcher(lower).find()) {
                toChoose += howMany(lower);
                kinds.addAll(kindsOf(lower));
            } else if (!part.isBlank()) {
                known.add(part.substring(0, 1).toUpperCase(Locale.ROOT) + part.substring(1));
            }
        }
        return new Toolbox(List.copyOf(known), toChoose, List.copyOf(kinds));
    }

    private static List<String> partsOf(String said) {
        return BETWEEN_SEVERAL.matcher(said.toLowerCase(Locale.ROOT)).find()
                ? List.of(said)
                : List.of(CUTS.split(said));
    }

    private static int howMany(String part) {
        return NUMBERS.entrySet().stream()
                .filter(each -> Pattern.compile("\\b" + each.getKey() + "\\b")
                        .matcher(part)
                        .find())
                .mapToInt(Map.Entry::getValue)
                .max()
                .orElse(1);
    }

    private static Set<String> kindsOf(String part) {
        var some = new LinkedHashSet<String>();
        KINDS.forEach((kind, words) -> {
            if (words.matcher(part).find()) {
                some.add(kind);
            }
        });
        return some;
    }
}
