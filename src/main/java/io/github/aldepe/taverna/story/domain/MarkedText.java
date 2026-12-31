package io.github.aldepe.taverna.story.domain;

import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.Texts;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A text with a few marks of Markdown: **bold**, *italics*, "## " for a heading, "- " and "1. " for lists, and
 * [Elvira](page:...) to point at another page. A bar in front of a mark makes it a normal letter.
 */
public record MarkedText(String value) {

    public static final int MAX_LENGTH = 8000;

    public static final MarkedText EMPTY = new MarkedText("");

    private static final String ID = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";
    /**
     * Something after a bar, a mention, or stars. In that order, so that what is after a bar is never anything else. The
     * name does not go back to try another way, which with a strange text would never end.
     */
    private static final Pattern MARKS = Pattern.compile("\\\\(?<letter>[^\\n])"
            + "|\\[(?<name>(?:[^\\[\\]\\\\\\n]|\\\\[^\\n]){1,200}+)]\\(page:(?<page>" + ID + ")\\)"
            + "|(?<stars>\\*+)");

    private static final Pattern STARTS = Pattern.compile("^(?:## |- |\\d{1,3}\\. )", Pattern.MULTILINE);

    public MarkedText {
        value = Texts.paragraphs(value, MAX_LENGTH, StoryProblem.TEXT_TOO_LONG);
    }

    /** How it begins, for whoever has to recognise it in a list. */
    public String beginning(int longest) {
        var line = plain().lines()
                .filter(it -> !it.isBlank())
                .findFirst()
                .orElse("")
                .strip();
        return line.length() <= longest ? line : line.substring(0, longest - 1).strip() + "…";
    }

    /** What a person would read, to look for something in it. */
    public String plain() {
        return MARKS.matcher(STARTS.matcher(value).replaceAll("")).replaceAll(found -> quoted(plain(found)));
    }

    private static String plain(MatchResult found) {
        if (found.group("letter") != null) {
            return found.group("letter");
        }
        return found.group("name") == null ? "" : new MarkedText(found.group("name")).plain();
    }

    /** The pages that it points at. */
    public Set<PageId> mentions() {
        var pages = new LinkedHashSet<PageId>();
        MARKS.matcher(value).results().map(found -> found.group("page")).forEach(page -> {
            if (page != null) {
                pages.add(new PageId(UUID.fromString(page)));
            }
        });
        return pages;
    }

    /** For somebody who does not know some of the pages. The names stay, and nothing says that there is a page behind. */
    public MarkedText pointingOnlyAt(Predicate<PageId> known) {
        return new MarkedText(MARKS.matcher(value)
                .replaceAll(found -> quoted(
                        found.group("page") == null || known.test(new PageId(UUID.fromString(found.group("page"))))
                                ? found.group()
                                : found.group("name"))));
    }

    private static String quoted(String text) {
        return Matcher.quoteReplacement(text);
    }
}
