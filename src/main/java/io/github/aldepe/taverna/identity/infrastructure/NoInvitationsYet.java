package io.github.aldepe.taverna.identity.infrastructure;

import io.github.aldepe.taverna.identity.InvitationCheck;
import org.springframework.stereotype.Component;

/** Until there are campaigns nobody hands out invitations, so only the first account can be created. */
@Component
class NoInvitationsYet implements InvitationCheck {

    @Override
    public boolean works(String invitation) {
        return false;
    }
}
