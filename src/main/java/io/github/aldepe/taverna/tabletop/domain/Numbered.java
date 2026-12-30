package io.github.aldepe.taverna.tabletop.domain;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Gives a number to the ones who are alike, after the ones that there already are. */
public final class Numbered {

    private static final Pattern NUMBER = Pattern.compile("\\d{1,4}$");

    private final Map<String, Integer> last = new HashMap<>();
    private final Map<String, Long> howMany = new HashMap<>();

    /** The names of the ones who were on the map, and the kinds of the ones who are arriving. */
    public Numbered(Collection<Look> before, List<String> arriving) {
        for (var look : before) {
            last.merge(key(look.kind()), numberOf(look.name()), Math::max);
        }
        arriving.forEach(name -> howMany.merge(key(name), 1L, Long::sum));
    }

    /** Somebody who is the only one of their kind does not need a number. */
    public String next(String kind) {
        var key = key(kind);
        if (!last.containsKey(key) && howMany.getOrDefault(key, 1L) == 1) {
            return kind;
        }
        return kind + " " + last.merge(key, 1, Integer::sum);
    }

    private static String key(String kind) {
        return kind.toLowerCase(Locale.ROOT);
    }

    /** One without a number counts as the first one. */
    private static int numberOf(String name) {
        return NUMBER.matcher(name)
                .results()
                .map(found -> Integer.parseInt(found.group()))
                .findFirst()
                .orElse(1);
    }
}
