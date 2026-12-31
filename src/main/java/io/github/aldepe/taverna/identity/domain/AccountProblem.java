package io.github.aldepe.taverna.identity.domain;

import io.github.aldepe.taverna.shared.Reason;

public enum AccountProblem implements Reason {
    WRONG_CREDENTIALS(Kind.NOT_SIGNED_IN, "The email address or the password is not right."),
    WRONG_PASSWORD(Kind.NOT_ALLOWED, "The current password is not right."),
    INVITATION_NEEDED(Kind.NOT_ALLOWED, "A new account needs an invitation that still works."),
    LINK_NOT_VALID(Kind.NO_LONGER_VALID, "The link has expired or has already been used."),
    EMAIL_TAKEN(Kind.CONFLICT, "There is already an account with this email address."),
    EMAIL_NOT_VALID(Kind.NOT_ACCEPTABLE, "This is not an email address."),
    NAME_NOT_VALID(Kind.NOT_ACCEPTABLE, "The name needs between 1 and 40 characters."),
    PASSWORD_TOO_SHORT(Kind.NOT_ACCEPTABLE, "The password needs at least 12 characters."),
    PASSWORD_TOO_LONG(Kind.NOT_ACCEPTABLE, "The password cannot have more than 128 characters."),
    PASSWORD_TOO_EASY(Kind.NOT_ACCEPTABLE, "The password is too easy to guess."),
    MAIL_NOT_SENT(Kind.UNAVAILABLE, "The mail server did not accept the message."),
    WITHOUT_MAIL(Kind.CONFLICT, "This Taverna does not send messages. The link is made in its PC."),
    ONLY_THE_KEEPER(Kind.NOT_ALLOWED, "Only whoever has this Taverna in their PC can do this.");

    private final Kind kind;
    private final String explanation;

    AccountProblem(Kind kind, String explanation) {
        this.kind = kind;
        this.explanation = explanation;
    }

    @Override
    public Kind kind() {
        return kind;
    }

    @Override
    public String explanation() {
        return explanation;
    }
}
