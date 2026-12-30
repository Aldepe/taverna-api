package io.github.aldepe.taverna.identity.infrastructure.rest;

import io.github.aldepe.taverna.identity.application.RequestPasswordReset;
import io.github.aldepe.taverna.identity.application.ResetPassword;
import io.github.aldepe.taverna.identity.domain.EmailAddress;
import io.github.aldepe.taverna.platform.Caller;
import io.github.aldepe.taverna.shared.Secrets;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.task.TaskExecutor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/v1/password-resets", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "password-reset")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = AccountProblemResponse.class)))
class PasswordResetController {

    private static final Logger LOG = LoggerFactory.getLogger(PasswordResetController.class);

    private final RequestPasswordReset requestPasswordReset;
    private final ResetPassword resetPassword;
    private final AccountLimits limits;
    private final TaskExecutor background;

    PasswordResetController(
            RequestPasswordReset requestPasswordReset,
            ResetPassword resetPassword,
            AccountLimits limits,
            TaskExecutor applicationTaskExecutor) {
        this.requestPasswordReset = requestPasswordReset;
        this.resetPassword = resetPassword;
        this.limits = limits;
        this.background = applicationTaskExecutor;
    }

    /** In the background, because the time it takes would say whether the address has an account. */
    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(
            operationId = "requestPasswordReset",
            summary = "Ask for the message with the link to change the password")
    @ApiResponse(responseCode = "202", description = "If the address has an account, a message is on its way")
    void request(@Valid @RequestBody PasswordResetRequest body, HttpServletRequest request) {
        var email = new EmailAddress(body.email());
        requestPasswordReset.mustBePossible();
        limits.message(email, Caller.of(request).house());
        background.execute(() -> send(email));
    }

    @PostMapping("/completion")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "resetPassword", summary = "Change the password with the link. It closes every session")
    void complete(@Valid @RequestBody NewPasswordRequest body, HttpServletRequest request) {
        limits.link(Caller.of(request).house());
        resetPassword.execute(body.secret(), body.password());
    }

    private void send(EmailAddress email) {
        try {
            requestPasswordReset.execute(email);
        } catch (RuntimeException error) {
            LOG.error("The message to change a password could not be sent", error);
        }
    }

    record PasswordResetRequest(
            @NotBlank @Size(max = EmailAddress.MAX_LENGTH) String email) {}

    record NewPasswordRequest(
            @NotBlank @Size(max = Secrets.LENGTH) String secret,
            @NotBlank @Size(max = 1000) String password) {

        @Override
        public String toString() {
            return "NewPasswordRequest";
        }
    }
}
