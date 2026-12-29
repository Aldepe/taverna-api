package io.github.aldepe.taverna.campaigns.application;

import io.github.aldepe.taverna.identity.InvitationCheck;
import io.github.aldepe.taverna.shared.UseCase;
import java.time.Clock;

/** Tells the accounts who can have one. */
@UseCase
public class InvitationWorks implements InvitationCheck {

    private final InvitationRepositoryPort invitations;
    private final Clock clock;

    public InvitationWorks(InvitationRepositoryPort invitations, Clock clock) {
        this.invitations = invitations;
        this.clock = clock;
    }

    @Override
    public boolean works(String secret) {
        return invitations
                .find(secret)
                .filter(invitation -> invitation.worksAt(clock.instant()))
                .isPresent();
    }
}
