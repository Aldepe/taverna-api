package io.github.aldepe.taverna.failures.domain;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.Secrets;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Something that nobody expected and has just happened. What it says is cut where it does not fit, because half of it is
 * better than another failure.
 *
 * @param doing what somebody was doing, such as a request without its identifiers
 */
public record Mishap(Side side, String doing, String message, String trace, String browser, Optional<AccountId> who) {

    public static final int LONGEST_DOING = 200;
    public static final int LONGEST_MESSAGE = 500;
    public static final int LONGEST_TRACE = 8000;
    public static final int LONGEST_BROWSER = 300;

    private static final int LINES_THAT_COUNT = 4;

    /** The identifiers, the numbers of the lines and the name that each version gives to a file. */
    private static final Pattern WHAT_CHANGES_EACH_TIME =
            Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F-]{27}|-[A-Z0-9]{8}\\.js|\\d+");

    public Mishap {
        Objects.requireNonNull(side, "side");
        Objects.requireNonNull(who, "who");
        doing = cut(doing, LONGEST_DOING);
        message = cut(message, LONGEST_MESSAGE);
        trace = cut(trace, LONGEST_TRACE);
        browser = cut(browser, LONGEST_BROWSER);
    }

    private static String cut(String text, int longest) {
        // PostgreSQL does not take a zero inside a text.
        var clean = text == null ? "" : text.replace("\0", "").strip();
        return clean.length() <= longest ? clean : clean.substring(0, longest - 1) + "…";
    }

    /** Two mishaps with the same one are the same failure, whoever they happen to. */
    public String fingerprint() {
        var beginning = trace.lines().limit(LINES_THAT_COUNT).toList();
        var what = String.join("\n", side.name(), doing, beginning.isEmpty() ? message : String.join("\n", beginning));
        return Secrets.hash(WHAT_CHANGES_EACH_TIME.matcher(what).replaceAll("#"));
    }
}
