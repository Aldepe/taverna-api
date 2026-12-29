package io.github.aldepe.taverna.identity.domain;

import io.github.aldepe.taverna.shared.RefusedException;
import java.util.Locale;
import java.util.regex.Pattern;

/** An address where somebody receives email. Capital letters make no difference. */
public record EmailAddress(String value) {

    public static final int MAX_LENGTH = 254;

    /** The same rule that browsers apply to a field of type email. */
    private static final Pattern FORMAT = Pattern.compile("[a-z0-9.!#$%&'*+/=?^_`{|}~-]+@"
            + "[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)*");

    public EmailAddress {
        value = value.strip().toLowerCase(Locale.ROOT);
        if (value.length() > MAX_LENGTH || !FORMAT.matcher(value).matches()) {
            throw new RefusedException(AccountProblem.EMAIL_NOT_VALID);
        }
    }

    /** What comes before the @. */
    String user() {
        return value.substring(0, value.lastIndexOf('@'));
    }

    @Override
    public String toString() {
        return value;
    }
}
