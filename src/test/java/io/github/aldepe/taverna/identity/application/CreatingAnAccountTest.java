package io.github.aldepe.taverna.identity.application;

import static io.github.aldepe.taverna.identity.domain.AccountProblem.INVITATION_NEEDED;
import static io.github.aldepe.taverna.identity.domain.AccountProblem.LINK_NOT_VALID;
import static io.github.aldepe.taverna.identity.domain.AccountProblem.PASSWORD_TOO_SHORT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import io.github.aldepe.taverna.identity.InvitationCheck;
import io.github.aldepe.taverna.identity.domain.AccountProblem;
import io.github.aldepe.taverna.identity.domain.EmailAddress;
import io.github.aldepe.taverna.identity.domain.EmailLink;
import io.github.aldepe.taverna.shared.RefusedException;
import java.util.HashSet;
import java.util.Set;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

class CreatingAnAccountTest {

    private static final EmailAddress NEREA = new EmailAddress("nerea@ejemplo.es");
    private static final String INVITATION = "invitation";
    private static final String PASSWORD = "tres tristes trasgos";

    private final Doubles world = new Doubles();
    private final Set<String> invitations = new HashSet<>(Set.of(INVITATION));
    private final InvitationCheck check = invitations::contains;

    private final RequestAccount requestAccount =
            new RequestAccount(world.accounts, check, world.links, world.mail, world.clock);
    private final CreateAccount createAccount =
            new CreateAccount(world.accounts, check, world.links, world.passwords, world.clock);

    @Test
    void theFirstPersonNeedsNoInvitation() {
        requestAccount.execute(NEREA, null);
        var account = createAccount.execute(world.mail.lastSecret, null, "Nerea", PASSWORD);

        assertThat(world.accounts.find(NEREA)).contains(account);
        assertThat(world.accounts.passwordHashOf(account.id())).contains("hash of " + PASSWORD);
    }

    @Test
    void afterThatAnInvitationIsNeeded() {
        world.accounts.has("jon@ejemplo.es", PASSWORD);

        refused(() -> requestAccount.execute(NEREA, null), INVITATION_NEEDED);
        refused(() -> requestAccount.execute(NEREA, "made up"), INVITATION_NEEDED);
        assertThat(world.mail.sent).isEmpty();

        requestAccount.execute(NEREA, INVITATION);
        assertThat(world.mail.sent).containsExactly("create nerea@ejemplo.es invitation");
    }

    @Test
    void whatIsNotAnInvitationNeverGoesInTheMessage() {
        requestAccount.execute(NEREA, "\"><b>made up");

        assertThat(world.mail.sent).containsExactly("create nerea@ejemplo.es null");
    }

    @Test
    void theInvitationHasToWorkUntilTheEnd() {
        world.accounts.has("jon@ejemplo.es", PASSWORD);
        requestAccount.execute(NEREA, INVITATION);
        invitations.clear();

        refused(() -> createAccount.execute(world.mail.lastSecret, INVITATION, "Nerea", PASSWORD), INVITATION_NEEDED);
    }

    @Test
    void whoAlreadyHasAnAccountOnlyFindsOutInTheMessage() {
        world.accounts.has(NEREA.value(), PASSWORD);

        requestAccount.execute(NEREA, INVITATION);

        assertThat(world.mail.sent).containsExactly("already nerea@ejemplo.es invitation");
        assertThat(world.links.saved).isEmpty();
    }

    @Test
    void aLinkWorksOnce() {
        requestAccount.execute(NEREA, null);
        createAccount.execute(world.mail.lastSecret, INVITATION, "Nerea", PASSWORD);

        refused(() -> createAccount.execute(world.mail.lastSecret, INVITATION, "Otra", PASSWORD), LINK_NOT_VALID);
    }

    @Test
    void aLinkExpires() {
        requestAccount.execute(NEREA, null);
        world.clock.advance(EmailLink.DURATION);

        refused(() -> createAccount.execute(world.mail.lastSecret, null, "Nerea", PASSWORD), LINK_NOT_VALID);
    }

    @Test
    void theLinksForOtherThingsDoNotCreateAccounts() {
        world.accounts.has(NEREA.value(), PASSWORD);
        new RequestPasswordReset(world.accounts, world.links, world.mail, world.clock).execute(NEREA);

        refused(() -> createAccount.execute(world.mail.lastSecret, INVITATION, "Nerea", PASSWORD), LINK_NOT_VALID);
    }

    @Test
    void aBadPasswordDoesNotUseUpTheLink() {
        requestAccount.execute(NEREA, null);

        refused(() -> createAccount.execute(world.mail.lastSecret, null, "Nerea", "corta"), PASSWORD_TOO_SHORT);

        assertThat(createAccount.execute(world.mail.lastSecret, null, "Nerea", PASSWORD))
                .isNotNull();
    }

    @Test
    void theExpiredLinksAreCleanedWhenAnotherIsAskedFor() {
        requestAccount.execute(new EmailAddress("jon@ejemplo.es"), null);
        world.clock.advance(EmailLink.DURATION);

        requestAccount.execute(NEREA, null);

        assertThat(world.links.saved.values()).extracting(EmailLink::email).containsExactly(NEREA);
    }

    private static void refused(ThrowingCallable action, AccountProblem reason) {
        assertThatExceptionOfType(RefusedException.class).isThrownBy(action).returns(reason, RefusedException::reason);
    }
}
