package io.github.aldepe.taverna.identity.application;

import static io.github.aldepe.taverna.NoLogbook.NOBODY_WRITES;
import static io.github.aldepe.taverna.identity.domain.AccountProblem.LINK_NOT_VALID;
import static io.github.aldepe.taverna.identity.domain.AccountProblem.PASSWORD_TOO_EASY;
import static io.github.aldepe.taverna.identity.domain.AccountProblem.WRONG_CREDENTIALS;
import static io.github.aldepe.taverna.identity.domain.AccountProblem.WRONG_PASSWORD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import io.github.aldepe.taverna.identity.domain.Account;
import io.github.aldepe.taverna.identity.domain.AccountProblem;
import io.github.aldepe.taverna.identity.domain.EmailAddress;
import io.github.aldepe.taverna.shared.RefusedException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

class KeepingAnAccountSafeTest {

    private static final String OLD = "tres tristes trasgos";
    private static final String NEW = "cuatro ogros contentos";
    private static final UUID THIS_SESSION = UUID.randomUUID();

    private final Doubles world = new Doubles();
    private final Account nerea = world.accounts.has("nerea@ejemplo.es", OLD);

    @Test
    void signsInWithTheRightPassword() {
        assertThat(signIn("NEREA@ejemplo.es", OLD)).isEqualTo(nerea);
    }

    @Test
    void doesNotSayWhetherTheAddressOrThePasswordIsWrong() {
        refused(() -> signIn("nerea@ejemplo.es", NEW), WRONG_CREDENTIALS);
        var comparisons = world.passwords.comparisons;

        refused(() -> signIn("nobody@ejemplo.es", OLD), WRONG_CREDENTIALS);

        // Without this comparison the answer would be faster, and the time would give it away.
        assertThat(world.passwords.comparisons).isEqualTo(comparisons + 1);
    }

    @Test
    void changingThePasswordClosesTheOtherSessions() {
        new ChangePassword(world.accounts, world.passwords, world.sessions, NOBODY_WRITES)
                .execute(nerea.id(), THIS_SESSION, OLD, NEW);

        assertThat(signIn("nerea@ejemplo.es", NEW)).isEqualTo(nerea);
        assertThat(world.sessions.closed).containsExactly("all of " + nerea.id() + " except " + THIS_SESSION);
    }

    @Test
    void changingThePasswordNeedsTheCurrentOneAndAGoodNewOne() {
        var changePassword = new ChangePassword(world.accounts, world.passwords, world.sessions, NOBODY_WRITES);

        refused(() -> changePassword.execute(nerea.id(), THIS_SESSION, "wrong", NEW), WRONG_PASSWORD);
        refused(() -> changePassword.execute(nerea.id(), THIS_SESSION, OLD, "nerea nerea nerea"), PASSWORD_TOO_EASY);

        assertThat(world.accounts.passwordHashOf(nerea.id())).contains("hash of " + OLD);
        assertThat(world.sessions.closed).isEmpty();
    }

    @Test
    void aLinkChangesAForgottenPasswordAndClosesEverySession() {
        request("nerea@ejemplo.es");
        reset().execute(world.mail.lastSecret, NEW);

        assertThat(signIn("nerea@ejemplo.es", NEW)).isEqualTo(nerea);
        assertThat(world.sessions.closed).containsExactly("all of " + nerea.id());
    }

    @Test
    void aForgottenPasswordIsNotChangedForAnEasyOne() {
        request("nerea@ejemplo.es");

        refused(() -> reset().execute(world.mail.lastSecret, "nerea nerea nerea"), PASSWORD_TOO_EASY);

        assertThat(world.accounts.passwordHashOf(nerea.id())).contains("hash of " + OLD);
    }

    @Test
    void theOlderLinksStopWorkingToo() {
        request("nerea@ejemplo.es");
        var older = world.mail.lastSecret;
        request("nerea@ejemplo.es");
        reset().execute(world.mail.lastSecret, NEW);

        refused(() -> reset().execute(older, OLD), LINK_NOT_VALID);
    }

    @Test
    void anAddressWithoutAnAccountGetsNoMessage() {
        request("nobody@ejemplo.es");

        assertThat(world.mail.sent).isEmpty();
    }

    @Test
    void aLinkForAnAccountThatIsGoneDoesNothing() {
        request("nerea@ejemplo.es");
        world.accounts.delete(nerea.id());

        refused(() -> reset().execute(world.mail.lastSecret, NEW), LINK_NOT_VALID);
    }

    @Test
    void deletingTheAccountNeedsThePassword() {
        refused(() -> delete(List.of(), "wrong"), WRONG_PASSWORD);

        assertThat(world.accounts.saved).containsKey(nerea.id());
    }

    @Test
    void theOtherModulesHearAboutItBeforeTheAccountIsDeleted() {
        var told = new ArrayList<Boolean>();

        delete(List.of(id -> told.add(world.accounts.saved.containsKey(id))), OLD);

        assertThat(told).containsExactly(true);
        assertThat(world.accounts.saved).isEmpty();
        assertThat(world.sessions.closed).containsExactly("all of " + nerea.id());
    }

    @Test
    void anotherModuleCanRefuse() {
        refused(
                () -> delete(
                        List.of(id -> {
                            throw new RefusedException(LINK_NOT_VALID);
                        }),
                        OLD),
                LINK_NOT_VALID);

        assertThat(world.accounts.saved).containsKey(nerea.id());
    }

    private Account signIn(String email, String password) {
        return new SignIn(world.accounts, world.passwords, NOBODY_WRITES).execute(new EmailAddress(email), password);
    }

    private void request(String email) {
        new RequestPasswordReset(world.accounts, world.links, Optional.of(world.mail), world.clock)
                .execute(new EmailAddress(email));
    }

    private ResetPassword reset() {
        return new ResetPassword(
                world.accounts, world.links, world.passwords, world.sessions, world.clock, NOBODY_WRITES);
    }

    private void delete(List<io.github.aldepe.taverna.identity.AccountRemoval> others, String password) {
        new DeleteAccount(world.accounts, world.passwords, world.sessions, others, NOBODY_WRITES)
                .execute(nerea.id(), password);
    }

    private static void refused(ThrowingCallable action, AccountProblem reason) {
        assertThatExceptionOfType(RefusedException.class).isThrownBy(action).returns(reason, RefusedException::reason);
    }
}
