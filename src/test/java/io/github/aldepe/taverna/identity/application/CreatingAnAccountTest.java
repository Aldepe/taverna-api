package io.github.aldepe.taverna.identity.application;

import static io.github.aldepe.taverna.NoLogbook.NOBODY_WRITES;
import static io.github.aldepe.taverna.identity.domain.AccountProblem.EMAIL_TAKEN;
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
import java.util.Optional;
import java.util.Set;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

class CreatingAnAccountTest {

    private static final EmailAddress NEREA = new EmailAddress("nerea@ejemplo.es");
    private static final String INVITATION = "invitation";
    private static final String PASSWORD = "tres tristes trasgos";
    private static final boolean NEAR = true;
    private static final boolean FAR = false;

    private final Doubles world = new Doubles();
    private final Set<String> invitations = new HashSet<>(Set.of(INVITATION));
    private final InvitationCheck check = invitations::contains;

    private final RequestAccount requestAccount =
            new RequestAccount(world.accounts, check, world.links, Optional.of(world.mail), world.clock);
    private final CreateAccount createAccount =
            new CreateAccount(world.accounts, check, world.links, world.passwords, world.clock, NOBODY_WRITES);

    @Test
    void theFirstPersonNeedsNoInvitation() {
        requestAccount.execute(NEREA, null, NEAR);
        var account = createAccount.execute(world.mail.lastSecret, null, "Nerea", PASSWORD);

        assertThat(world.accounts.find(NEREA)).contains(account);
        assertThat(world.accounts.passwordHashOf(account.id())).contains("hash of " + PASSWORD);
    }

    @Test
    void theFirstPersonIsTheOnlyOneWhoLooksAfterTaverna() {
        requestAccount.execute(NEREA, null, NEAR);
        var first = createAccount.execute(world.mail.lastSecret, null, "Nerea", PASSWORD);
        var jon = new EmailAddress("jon@ejemplo.es");
        requestAccount.execute(jon, INVITATION, NEAR);
        var second = createAccount.execute(world.mail.lastSecret, INVITATION, "Jon", PASSWORD);

        assertThat(first.keeper()).isTrue();
        assertThat(second.keeper()).isFalse();
    }

    @Test
    void butTheyHaveToBeNear() {
        refused(() -> requestAccount.execute(NEREA, null, FAR), INVITATION_NEEDED);
        assertThat(world.mail.sent).isEmpty();
    }

    @Test
    void afterThatAnInvitationIsNeeded() {
        world.accounts.has("jon@ejemplo.es", PASSWORD);

        refused(() -> requestAccount.execute(NEREA, null, NEAR), INVITATION_NEEDED);
        refused(() -> requestAccount.execute(NEREA, "made up", NEAR), INVITATION_NEEDED);
        assertThat(world.mail.sent).isEmpty();

        requestAccount.execute(NEREA, INVITATION, NEAR);
        assertThat(world.mail.sent).containsExactly("create nerea@ejemplo.es invitation");
    }

    @Test
    void withoutMailWhoeverAsksGetsTheSecretAtOnce() {
        var withoutMail = new RequestAccount(world.accounts, check, world.links, Optional.empty(), world.clock);
        world.accounts.has("jon@ejemplo.es", PASSWORD);

        refused(() -> withoutMail.execute(NEREA, null, NEAR), INVITATION_NEEDED);
        refused(() -> withoutMail.execute(new EmailAddress("jon@ejemplo.es"), INVITATION, NEAR), EMAIL_TAKEN);

        var secret = withoutMail.execute(NEREA, INVITATION, FAR).orElseThrow();
        assertThat(createAccount.execute(secret, INVITATION, "Nerea", PASSWORD).email())
                .isEqualTo(NEREA);
    }

    @Test
    void withMailTheSecretOnlyGoesInTheMessage() {
        assertThat(requestAccount.execute(NEREA, null, NEAR)).isEmpty();
        assertThat(world.mail.lastSecret).isNotBlank();
    }

    @Test
    void whatIsNotAnInvitationNeverGoesInTheMessage() {
        requestAccount.execute(NEREA, "\"><b>made up", NEAR);

        assertThat(world.mail.sent).containsExactly("create nerea@ejemplo.es null");
    }

    @Test
    void theInvitationHasToWorkUntilTheEnd() {
        world.accounts.has("jon@ejemplo.es", PASSWORD);
        requestAccount.execute(NEREA, INVITATION, NEAR);
        invitations.clear();

        refused(() -> createAccount.execute(world.mail.lastSecret, INVITATION, "Nerea", PASSWORD), INVITATION_NEEDED);
    }

    @Test
    void whoAlreadyHasAnAccountOnlyFindsOutInTheMessage() {
        world.accounts.has(NEREA.value(), PASSWORD);

        requestAccount.execute(NEREA, INVITATION, NEAR);

        assertThat(world.mail.sent).containsExactly("already nerea@ejemplo.es invitation");
        assertThat(world.links.saved).isEmpty();
    }

    @Test
    void aLinkWorksOnce() {
        requestAccount.execute(NEREA, null, NEAR);
        createAccount.execute(world.mail.lastSecret, INVITATION, "Nerea", PASSWORD);

        refused(() -> createAccount.execute(world.mail.lastSecret, INVITATION, "Otra", PASSWORD), LINK_NOT_VALID);
    }

    @Test
    void aLinkExpires() {
        requestAccount.execute(NEREA, null, NEAR);
        world.clock.advance(EmailLink.DURATION);

        refused(() -> createAccount.execute(world.mail.lastSecret, null, "Nerea", PASSWORD), LINK_NOT_VALID);
    }

    @Test
    void theLinksForOtherThingsDoNotCreateAccounts() {
        world.accounts.has(NEREA.value(), PASSWORD);
        new RequestPasswordReset(world.accounts, world.links, Optional.of(world.mail), world.clock).execute(NEREA);

        refused(() -> createAccount.execute(world.mail.lastSecret, INVITATION, "Nerea", PASSWORD), LINK_NOT_VALID);
    }

    @Test
    void aBadPasswordDoesNotUseUpTheLink() {
        requestAccount.execute(NEREA, null, NEAR);

        refused(() -> createAccount.execute(world.mail.lastSecret, null, "Nerea", "corta"), PASSWORD_TOO_SHORT);

        assertThat(createAccount.execute(world.mail.lastSecret, null, "Nerea", PASSWORD))
                .isNotNull();
    }

    @Test
    void theExpiredLinksAreCleanedWhenAnotherIsAskedFor() {
        requestAccount.execute(new EmailAddress("jon@ejemplo.es"), null, NEAR);
        world.clock.advance(EmailLink.DURATION);

        requestAccount.execute(NEREA, null, NEAR);

        assertThat(world.links.saved.values()).extracting(EmailLink::email).containsExactly(NEREA);
    }

    private static void refused(ThrowingCallable action, AccountProblem reason) {
        assertThatExceptionOfType(RefusedException.class).isThrownBy(action).returns(reason, RefusedException::reason);
    }
}
