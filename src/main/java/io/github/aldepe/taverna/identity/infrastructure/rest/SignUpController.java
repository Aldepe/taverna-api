package io.github.aldepe.taverna.identity.infrastructure.rest;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.identity.application.CreateAccount;
import io.github.aldepe.taverna.identity.application.ReadEmailLink;
import io.github.aldepe.taverna.identity.application.RequestAccount;
import io.github.aldepe.taverna.identity.domain.EmailAddress;
import io.github.aldepe.taverna.identity.domain.EmailLink;
import io.github.aldepe.taverna.identity.infrastructure.session.BrowserSession;
import io.github.aldepe.taverna.platform.Caller;
import io.github.aldepe.taverna.shared.Secrets;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/v1", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "sign-up")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = AccountProblemResponse.class)))
class SignUpController {

    private static final Logger LOG = LoggerFactory.getLogger(SignUpController.class);

    private final RequestAccount requestAccount;
    private final CreateAccount createAccount;
    private final ReadEmailLink readEmailLink;
    private final BrowserSession sessions;
    private final AccountLimits limits;

    SignUpController(
            RequestAccount requestAccount,
            CreateAccount createAccount,
            ReadEmailLink readEmailLink,
            BrowserSession sessions,
            AccountLimits limits) {
        this.requestAccount = requestAccount;
        this.createAccount = createAccount;
        this.readEmailLink = readEmailLink;
        this.sessions = sessions;
        this.limits = limits;
    }

    @PostMapping("/sign-ups")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(operationId = "requestAccount", summary = "Ask for the message with the link to create an account")
    @ApiResponse(
            responseCode = "202",
            description = "The message has been sent. It does not say if there was an account")
    SignUpResponse requestAccount(@Valid @RequestBody SignUpRequest body, HttpServletRequest request) {
        var email = new EmailAddress(body.email());
        var caller = Caller.of(request);
        limits.message(email, caller.house());
        var secret = requestAccount.execute(email, body.invitation(), caller.isNear());
        return new SignUpResponse(secret.orElse(null));
    }

    @PostMapping("/email-links/check")
    @Operation(operationId = "checkEmailLink", summary = "What a link that was sent by email is for, without using it")
    @ApiResponse(responseCode = "200", description = "The link still works")
    EmailLinkResponse check(@Valid @RequestBody EmailLinkRequest body, HttpServletRequest request) {
        limits.link(Caller.of(request).house());
        return EmailLinkResponse.of(readEmailLink.execute(body.secret()));
    }

    @PostMapping("/accounts")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "createAccount", summary = "Create the account with the link, and sign in")
    @ApiResponse(responseCode = "201", description = "The session is in a cookie")
    AccountResponse create(@Valid @RequestBody CreateAccountRequest body, HttpServletRequest request) {
        limits.link(Caller.of(request).house());
        var account = createAccount.execute(body.secret(), body.invitation(), body.name(), body.password());
        LOG.info("New account: {}", account.id());
        sessions.open(request, account.id());
        return AccountResponse.of(account);
    }

    record SignUpRequest(
            @NotBlank @Size(max = EmailAddress.MAX_LENGTH) String email,

            @Schema(description = "Not needed for the first account") @Size(max = Secrets.LENGTH)
            String invitation) {

        @Override
        public String toString() {
            return "SignUpRequest";
        }
    }

    @JsonInclude(Include.NON_NULL)
    record SignUpResponse(
            @Schema(
                    description = "Only when Taverna does not send messages: the one of the link, to create the account"
                            + " right now")
            String secret) {

        @Override
        public String toString() {
            return "SignUpResponse";
        }
    }

    record EmailLinkRequest(
            @NotBlank @Size(max = Secrets.LENGTH) String secret) {

        @Override
        public String toString() {
            return "EmailLinkRequest";
        }
    }

    record EmailLinkResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) EmailLink.Purpose purpose,
            @Schema(requiredMode = RequiredMode.REQUIRED) String email) {

        static EmailLinkResponse of(EmailLink link) {
            return new EmailLinkResponse(link.purpose(), link.email().value());
        }
    }

    record CreateAccountRequest(
            @NotBlank @Size(max = Secrets.LENGTH) String secret,

            @Schema(description = "Not needed for the first account") @Size(max = Secrets.LENGTH)
            String invitation,

            @NotBlank @Size(max = 200) String name,
            @NotBlank @Size(max = 1000) String password) {

        @Override
        public String toString() {
            return "CreateAccountRequest";
        }
    }
}
