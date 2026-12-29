package io.github.aldepe.taverna.shared;

import java.util.regex.Pattern;

/** Cleans what people write before it is saved. */
public final class Texts {

    private static final Pattern SPACES = Pattern.compile("[\\s\\p{Z}\\p{Cc}]+");
    private static final Pattern SOMETHING_VISIBLE = Pattern.compile("[\\p{L}\\p{N}\\p{P}\\p{S}]");
    private static final Pattern CONTROL_EXCEPT_NEW_LINES = Pattern.compile("[\\p{Cc}&&[^\\n\\t]]");

    private Texts() {}

    /** A name fits in one line and has something to read in it. */
    public static String name(String text, int maxLength, Reason otherwise) {
        var clean = SPACES.matcher(text).replaceAll(" ").strip();
        if (clean.length() > maxLength || !SOMETHING_VISIBLE.matcher(clean).find()) {
            throw new RefusedException(otherwise);
        }
        return clean;
    }

    /** A longer text can have several lines, or be empty. */
    public static String paragraphs(String text, int maxLength, Reason otherwise) {
        var clean = CONTROL_EXCEPT_NEW_LINES
                .matcher(text.replace("\r\n", "\n"))
                .replaceAll("")
                .strip();
        if (clean.length() > maxLength) {
            throw new RefusedException(otherwise);
        }
        return clean;
    }
}
