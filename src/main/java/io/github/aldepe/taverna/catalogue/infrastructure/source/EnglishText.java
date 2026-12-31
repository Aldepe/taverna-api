package io.github.aldepe.taverna.catalogue.infrastructure.source;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** The open books are written with more marks than the ones that Taverna knows, and each one in its own way. */
final class EnglishText {

    // Each part has an end. The texts come from outside, and one that is made on purpose could take hours.
    private static final Pattern BREAK = Pattern.compile("<br\\s*/?>", Pattern.CASE_INSENSITIVE);
    private static final Pattern LINK = Pattern.compile("\\[([^\\]\\n]{1,300}+)]\\([^)\\n]{0,500}+\\)");
    private static final Pattern BOLD_AND_ITALIC =
            Pattern.compile("\\*\\*_([^\\n]{1,300}?)_\\*\\*|\\*\\*\\*([^*\\n]{1,300}+)\\*\\*\\*");
    private static final Pattern ITALIC = Pattern.compile("(?<![\\p{L}\\p{N}_])_([^_\\n]+)_(?![\\p{L}\\p{N}_])");
    private static final Pattern HEADING = Pattern.compile("^#+\\s+(.*)$");
    private static final Pattern BULLET = Pattern.compile("^[*•+–-]\\s+(.*)$");
    private static final Pattern NUMBERED = Pattern.compile("^\\d{1,3}\\. .*$");

    /** "3/day each: fly, invisibility (self only)", with or without marks around the beginning. */
    private static final Pattern SPELLS = Pattern.compile(
            "^(?:- )?\\**((?:at will|constant|\\d+/(?:day|rest)|cantrips?|\\d(?:st|nd|rd|th)[- ]level)[^:*]{0,80})\\**(?: ?\\(([^)]{0,80})\\))?:\\**\\s*(\\S.*)$",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern BETWEEN_SPELLS = Pattern.compile(",\\s*(?![^()]{0,200}\\))");
    private static final Pattern SPELL = Pattern.compile("^\\*?([^(*]{1,80}?)\\*?(\\s{0,3}\\(.*)?$");

    private EnglishText() {}

    /** Every line is a paragraph, except in the lists and in the tables. */
    static String clean(String text) {
        var lines = new ArrayList<String>();
        for (var line : withKnownMarks(text).split("\n")) {
            var clean = withKnownStart(line.strip());
            if (!clean.isEmpty()) {
                if (!lines.isEmpty() && !goTogether(lines.getLast(), clean)) {
                    lines.add("");
                }
                lines.add(clean);
            }
        }
        return String.join("\n", lines);
    }

    private static String withKnownMarks(String text) {
        var words = text.replace("\r\n", "\n").replace("&nbsp;", " ").replace("&amp;", "&");
        words = BREAK.matcher(words).replaceAll("\n");
        words = LINK.matcher(words).replaceAll("$1");
        words = BOLD_AND_ITALIC
                .matcher(words)
                .replaceAll(found -> "**" + quoted(found.group(1) == null ? found.group(2) : found.group(1)) + "**");
        return ITALIC.matcher(words).replaceAll("*$1*");
    }

    private static String quoted(String text) {
        return text.replace("\\", "\\\\").replace("$", "\\$");
    }

    private static String withKnownStart(String line) {
        var heading = HEADING.matcher(line);
        if (heading.matches()) {
            return "## " + heading.group(1).replace("*", "");
        }
        var bullet = BULLET.matcher(line);
        return bullet.matches() ? "- " + bullet.group(1) : line;
    }

    private static boolean goTogether(String before, String line) {
        return before.startsWith("|") && line.startsWith("|")
                || before.startsWith("- ") && line.startsWith("- ")
                || NUMBERED.matcher(before).matches() && NUMBERED.matcher(line).matches();
    }

    /** The spells of a monster, as the document writes them. Then, the ones of each day can be counted. */
    static String withSpells(String text) {
        var lines = new ArrayList<String>();
        for (var line : text.split("\n")) {
            var spells = SPELLS.matcher(line);
            if (spells.matches()) {
                if (!lines.isEmpty() && lines.getLast().isEmpty() && lines.size() > 1 && isAList(lines)) {
                    lines.removeLast();
                }
                lines.add("- **" + titled(spells) + ":** " + inItalics(spells.group(3)));
            } else {
                lines.add(line);
            }
        }
        return String.join("\n", lines);
    }

    private static boolean isAList(List<String> lines) {
        return lines.get(lines.size() - 2).startsWith("- ");
    }

    private static String titled(MatchResult spells) {
        var name = spells.group(1).strip();
        return Character.toUpperCase(name.charAt(0))
                + name.substring(1)
                + (spells.group(2) == null ? "" : " (" + spells.group(2) + ")");
    }

    private static String inItalics(String names) {
        return BETWEEN_SPELLS
                .splitAsStream(names)
                .map(String::strip)
                .filter(name -> !name.isEmpty())
                .map(name -> SPELL.matcher(name).replaceFirst("*$1*$2"))
                .collect(Collectors.joining(", "));
    }
}
