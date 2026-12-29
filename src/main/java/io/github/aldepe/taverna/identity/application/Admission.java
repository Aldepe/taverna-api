package io.github.aldepe.taverna.identity.application;

import io.github.aldepe.taverna.identity.InvitationCheck;
import io.github.aldepe.taverna.identity.domain.AccountProblem;
import io.github.aldepe.taverna.shared.RefusedException;

/** Who can have an account: the first person who arrives, and after that whoever has an invitation. */
final class Admission {

    private final AccountRepositoryPort accounts;
    private final InvitationCheck invitations;

    Admission(AccountRepositoryPort accounts, InvitationCheck invitations) {
        this.accounts = accounts;
        this.invitations = invitations;
    }

    void check(String invitation) {
        if (!hasInvitation(invitation) && !accounts.isEmpty()) {
            throw new RefusedException(AccountProblem.INVITATION_NEEDED);
        }
    }

    /** Two people who arrive at the same time cannot both be the first. */
    void checkBeforeCreating(String invitation) {
        if (!hasInvitation(invitation) && !accounts.isEmptyAndStaysSo()) {
            throw new RefusedException(AccountProblem.INVITATION_NEEDED);
        }
    }

    private boolean hasInvitation(String invitation) {
        return invitation != null && invitations.works(invitation);
    }
}
