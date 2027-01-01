package io.github.aldepe.taverna.identity.infrastructure.rest;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.identity.application.AccountMailPort;
import io.github.aldepe.taverna.identity.application.NobodyHasAnAccount;
import io.github.aldepe.taverna.identity.application.ReadAccount;
import io.github.aldepe.taverna.identity.application.SignIn;
import io.github.aldepe.taverna.identity.domain.EmailAddress;
import io.github.aldepe.taverna.identity.infrastructure.session.BrowserSession;
import io.github.aldepe.taverna.platform.Caller;
import io.github.aldepe.taverna.platform.RunningVersion;
import io.github.aldepe.taverna.shared.RefusedException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/v1/session", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "session")
class SessionController {

    private static final Logger LOG = LoggerFactory.getLogger(SessionController.class);

    private final SignIn signIn;
    private final ReadAccount readAccount;
    private final NobodyHasAnAccount nobodyHasAnAccount;
    private final BrowserSession sessions;
    private final AccountLimits limits;
    private final boolean sendsMail;
    private final RunningVersion version;

    SessionController(
            SignIn signIn,
            ReadAccount readAccount,
            NobodyHasAnAccount nobodyHasAnAccount,
            BrowserSession sessions,
            AccountLimits limits,
            Optional<AccountMailPort> mail,
            RunningVersion version) {
        this.signIn = signIn;
        this.readAccount = readAccount;
        this.nobodyHasAnAccount = nobodyHasAnAccount;
        this.sessions = sessions;
        this.limits = limits;
        this.sendsMail = mail.isPresent();
        this.version = version;
    }

    @GetMapping
    @Operation(operationId = "getSession", summary = "Who is signed in, if anybody is")
    @ApiResponse(responseCode = "200", description = "Also when nobody is signed in")
    SessionResponse current(@AuthenticationPrincipal SignedInAccount me, HttpServletRequest request) {
        var account = me == null ? null : readAccount.execute(me.id()).orElse(null);
        return account == null
                ? new SessionResponse(
                        null, Caller.of(request).isNear() && nobodyHasAnAccount.execute(), sendsMail, version.name())
                : new SessionResponse(AccountResponse.of(account), false, sendsMail, version.name());
    }

    @PostMapping
    @Operation(operationId = "signIn", summary = "Sign in")
    @ApiResponse(responseCode = "200", description = "The session is in a cookie")
    @ApiResponse(
            responseCode = "4XX",
            description = "The address or the password is not right, or there have been too many attempts",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = AccountProblemResponse.class)))
    AccountResponse signIn(@Valid @RequestBody SignInRequest body, HttpServletRequest request) {
        var email = new EmailAddress(body.email());
        var address = Caller.of(request).house();
        limits.signIn(email, address);
        try {
            var account = signIn.execute(email, body.password());
            limits.signedIn(email, address);
            sessions.open(request, account.id());
            return AccountResponse.of(account);
        } catch (RefusedException refusal) {
            LOG.warn("Somebody could not sign in from {}", address);
            throw refusal;
        }
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "signOut", summary = "Sign out")
    void signOut(HttpServletRequest request) {
        sessions.close(request);
    }

    @JsonInclude(Include.NON_NULL)
    record SessionResponse(
            @Schema(description = "Missing when nobody is signed in")
            AccountResponse account,

            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    description = "Whether Taverna is new, and the first account needs no invitation."
                            + " Only for whoever is in its PC or in the same network")
            boolean firstAccount,

            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    description = "Without messages, an account is created at once, and whoever has the PC of Taverna"
                            + " makes the links for a lost password")
            boolean sendsMail,

            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    description = "The one of the server. If it changes while a page is open, that page is an old one")
            String version) {}

    record SignInRequest(
            @NotBlank @Size(max = EmailAddress.MAX_LENGTH) String email,
            @NotBlank @Size(max = 1000) String password) {

        /** A record prints all its fields, and this one must never end up in a log. */
        @Override
        public String toString() {
            return "SignInRequest";
        }
    }
}
