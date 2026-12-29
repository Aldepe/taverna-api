package io.github.aldepe.taverna.identity.infrastructure.rest;

import io.github.aldepe.taverna.identity.domain.EmailAddress;
import io.github.aldepe.taverna.platform.AttemptLimiter;
import io.github.aldepe.taverna.shared.AccountId;
import org.springframework.stereotype.Component;

/** How many times each thing can be tried in 15 minutes. */
@Component
class AccountLimits {

    private static final int SIGN_INS_FROM_HERE_WITH_THIS_EMAIL = 10;
    private static final int SIGN_INS_FROM_HERE = 60;
    private static final int SIGN_INS_WITH_THIS_EMAIL = 100;
    private static final int MESSAGES_TO_THIS_EMAIL = 3;
    private static final int MESSAGES_FROM_HERE = 15;
    private static final int LINKS_FROM_HERE = 60;
    private static final int OWN_PASSWORD = 10;

    private final AttemptLimiter attempts;

    AccountLimits(AttemptLimiter attempts) {
        this.attempts = attempts;
    }

    /** The low limit counts per device, so that nobody can shut the owner out by failing on purpose from another. */
    void signIn(EmailAddress email, String address) {
        attempts.count("sign in from " + address, SIGN_INS_FROM_HERE);
        attempts.count("sign in as " + email, SIGN_INS_WITH_THIS_EMAIL);
        attempts.count(signInFromHereAs(email, address), SIGN_INS_FROM_HERE_WITH_THIS_EMAIL);
    }

    void signedIn(EmailAddress email, String address) {
        attempts.forget(signInFromHereAs(email, address));
    }

    /** Taverna must not be of any use to fill the mailbox of somebody. */
    void message(EmailAddress email, String address) {
        attempts.count("messages from " + address, MESSAGES_FROM_HERE);
        attempts.count("messages to " + email, MESSAGES_TO_THIS_EMAIL);
    }

    void link(String address) {
        attempts.count("links from " + address, LINKS_FROM_HERE);
    }

    void ownPassword(AccountId account) {
        attempts.count("own password of " + account, OWN_PASSWORD);
    }

    private static String signInFromHereAs(EmailAddress email, String address) {
        return "sign in from " + address + " as " + email;
    }
}
