package io.github.aldepe.taverna.identity;

/** Whoever hands out invitations says here which ones still work. Without one, nobody can create an account. */
public interface InvitationCheck {

    boolean works(String invitation);
}
