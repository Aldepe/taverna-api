package io.github.aldepe.taverna.identity.domain;

import io.github.aldepe.taverna.shared.RefusedException;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * A long password is better than a complicated one, so there are no rules about symbols or numbers.
 *
 * <p>What is refused is what would be tried first: the usual words, the name or address of the person, and runs of keys.
 */
public final class PasswordRules {

    public static final int MIN_LENGTH = 12;
    public static final int MAX_LENGTH = 128;

    private static final int MIN_DIFFERENT_CHARACTERS = 5;
    private static final int MIN_LENGTH_WITHOUT_EASY_PARTS = 8;
    private static final int SHORTEST_EASY_PART = 3;
    private static final int RUN = 4;

    private static final List<String> USUAL_WORDS =
            List.of("password", "contraseña", "contrasena", "taverna", "dragones", "mazmorras", "dungeons", "dragons");
    private static final List<String> ROWS_OF_KEYS =
            List.of("01234567890", "abcdefghijklmnopqrstuvwxyz", "qwertyuiop", "asdfghjklñ", "zxcvbnm");

    private PasswordRules() {}

    public static void check(String password, EmailAddress email, String name) {
        var length = password.codePointCount(0, password.length());
        if (length < MIN_LENGTH) {
            throw new RefusedException(AccountProblem.PASSWORD_TOO_SHORT);
        }
        if (length > MAX_LENGTH) {
            throw new RefusedException(AccountProblem.PASSWORD_TOO_LONG);
        }
        if (isEasy(password.toLowerCase(Locale.ROOT), email, name.toLowerCase(Locale.ROOT))) {
            throw new RefusedException(AccountProblem.PASSWORD_TOO_EASY);
        }
    }

    private static boolean isEasy(String password, EmailAddress email, String name) {
        if (password.contains(email.value()) || password.chars().distinct().count() < MIN_DIFFERENT_CHARACTERS) {
            return true;
        }
        var rest = Stream.concat(USUAL_WORDS.stream(), Stream.of(email.user(), name))
                .filter(part -> part.length() >= SHORTEST_EASY_PART)
                .reduce(password, (text, part) -> text.replace(part, ""));
        return withoutRuns(rest).length() < MIN_LENGTH_WITHOUT_EASY_PARTS;
    }

    /** Leaves out runs such as 1234, qwerty or, backwards, 4321. */
    private static String withoutRuns(String text) {
        var rest = new StringBuilder();
        var position = 0;
        while (position < text.length()) {
            var run = runAt(text, position);
            if (run >= RUN) {
                position += run;
            } else {
                rest.append(text.charAt(position));
                position++;
            }
        }
        return rest.toString();
    }

    private static int runAt(String text, int start) {
        var longest = 0;
        for (var row : ROWS_OF_KEYS) {
            for (var keys : List.of(row, new StringBuilder(row).reverse().toString())) {
                var end = start + 1;
                while (end <= text.length() && keys.contains(text.substring(start, end))) {
                    end++;
                }
                longest = Math.max(longest, end - 1 - start);
            }
        }
        return longest;
    }
}
