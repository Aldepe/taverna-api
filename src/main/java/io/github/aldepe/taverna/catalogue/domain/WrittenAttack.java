package io.github.aldepe.taverna.catalogue.domain;

import io.github.aldepe.taverna.rulebook.Beast;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The numbers of an attack, which in the sheet of a monster are inside of its text, in Spanish or in English. */
public final class WrittenAttack {

    private static final Pattern HIT =
            Pattern.compile("(?:Tirada de ataque|Attack Roll)[^*:]*:\\**\\s*([+−-]\\d+)|([+−-]\\d+) to hit");
    private static final Pattern NEAR = Pattern.compile("cuerpo a cuerpo|melee", Pattern.CASE_INSENSITIVE);
    private static final Pattern FAR = Pattern.compile("a distancia|ranged", Pattern.CASE_INSENSITIVE);
    private static final Pattern RANGE = Pattern.compile("([\\d,]+/[\\d,]+) (?:m|ft)");
    private static final Pattern HURT = Pattern.compile(
            "(\\d+)(?: \\((\\d+d\\d+)(?:\\s?([+−-])\\s?(\\d+))?\\))? (?:de daño(?: de)? (\\p{L}+)|(\\p{L}+) damage)");

    private static final Map<String, String> IN_SPANISH = Map.ofEntries(
            Map.entry("slashing", "cortante"),
            Map.entry("piercing", "perforante"),
            Map.entry("bludgeoning", "contundente"),
            Map.entry("fire", "fuego"),
            Map.entry("cold", "frío"),
            Map.entry("lightning", "relámpago"),
            Map.entry("thunder", "trueno"),
            Map.entry("acid", "ácido"),
            Map.entry("poison", "veneno"),
            Map.entry("necrotic", "necrótico"),
            Map.entry("radiant", "radiante"),
            Map.entry("psychic", "psíquico"),
            Map.entry("force", "fuerza"));

    private WrittenAttack() {}

    /** Empty when it is something else that it does. */
    public static Optional<Beast.Attack> in(Feature feature) {
        var text = feature.text();
        var hit = HIT.matcher(text);
        var hurt = HURT.matcher(text);
        if (!hit.find() || !hurt.find(hit.end())) {
            return Optional.empty();
        }
        var range = RANGE.matcher(text);
        return Optional.of(new Beast.Attack(
                feature.name(),
                FAR.matcher(text).find() && !NEAR.matcher(text).find(),
                range.find() ? range.group(1) : "",
                number(hit.group(1) != null ? hit.group(1) : hit.group(2)),
                hurt.group(2) != null ? hurt.group(2) : hurt.group(1),
                bonus(hurt),
                typeOf(hurt)));
    }

    private static int bonus(Matcher hurt) {
        return hurt.group(4) == null ? 0 : number(hurt.group(3) + hurt.group(4));
    }

    private static int number(String written) {
        return Integer.parseInt(written.replace('−', '-'));
    }

    private static String typeOf(Matcher hurt) {
        var word = (hurt.group(5) != null ? hurt.group(5) : hurt.group(6)).toLowerCase(Locale.ROOT);
        return IN_SPANISH.getOrDefault(word, word);
    }
}
