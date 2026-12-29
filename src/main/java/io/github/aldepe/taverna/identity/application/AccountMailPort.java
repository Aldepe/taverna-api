package io.github.aldepe.taverna.identity.application;

import io.github.aldepe.taverna.identity.domain.EmailAddress;

/** Each method sends its message before it ends, or refuses if the mail server does not take it. */
public interface AccountMailPort {

    /** The invitation goes in the link, because the message may be opened in another device. */
    void sendLinkToCreateAccount(EmailAddress to, String secret, String invitation);

    void sayThereIsAnAccountAlready(EmailAddress to, String invitation);

    void sendLinkToResetPassword(EmailAddress to, String secret);
}
