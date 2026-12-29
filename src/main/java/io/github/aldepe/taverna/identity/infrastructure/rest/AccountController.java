package io.github.aldepe.taverna.identity.infrastructure.rest;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.identity.application.ChangeName;
import io.github.aldepe.taverna.identity.application.ChangePassword;
import io.github.aldepe.taverna.identity.application.DeleteAccount;
import io.github.aldepe.taverna.identity.infrastructure.session.OpenSession;
import io.github.aldepe.taverna.identity.infrastructure.session.OpenSessions;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Always about the account that is signed in. There is no way to name another one. */
@RestController
@RequestMapping(path = "/api/v1/account", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "account")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = AccountProblemResponse.class)))
class AccountController {

    private static final Logger LOG = LoggerFactory.getLogger(AccountController.class);

    private final ChangeName changeName;
    private final ChangePassword changePassword;
    private final DeleteAccount deleteAccount;
    private final OpenSessions sessions;
    private final AccountLimits limits;

    AccountController(
            ChangeName changeName,
            ChangePassword changePassword,
            DeleteAccount deleteAccount,
            OpenSessions sessions,
            AccountLimits limits) {
        this.changeName = changeName;
        this.changePassword = changePassword;
        this.deleteAccount = deleteAccount;
        this.sessions = sessions;
        this.limits = limits;
    }

    @PutMapping("/name")
    @Operation(operationId = "changeName", summary = "Change the name that the others see")
    @ApiResponse(responseCode = "200")
    AccountResponse changeName(@AuthenticationPrincipal SignedInAccount me, @Valid @RequestBody NameRequest body) {
        return AccountResponse.of(changeName.execute(me.id(), body.name()));
    }

    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "changePassword", summary = "Change the password. It closes the other sessions")
    void changePassword(@AuthenticationPrincipal SignedInAccount me, @Valid @RequestBody PasswordRequest body) {
        limits.ownPassword(me.id());
        changePassword.execute(me.id(), me.session(), body.currentPassword(), body.newPassword());
    }

    /** Not a DELETE, because it has to carry the password and a DELETE has no body. */
    @PostMapping("/deletion")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "deleteAccount",
            summary = "Delete the account for ever. Not while it is the DM of a campaign")
    void delete(@AuthenticationPrincipal SignedInAccount me, @Valid @RequestBody DeletionRequest body) {
        limits.ownPassword(me.id());
        deleteAccount.execute(me.id(), body.password());
        LOG.info("Account deleted: {}", me.id());
    }

    @GetMapping("/sessions")
    @Operation(operationId = "listSessions", summary = "Where the account is signed in")
    @ApiResponse(responseCode = "200")
    List<OpenSessionResponse> sessions(@AuthenticationPrincipal SignedInAccount me) {
        return sessions.of(me.id()).stream()
                .map(session -> OpenSessionResponse.of(session, me.session()))
                .toList();
    }

    @DeleteMapping("/sessions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "closeSession", summary = "Sign out in one of those places")
    void closeSession(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID id) {
        sessions.close(me.id(), id);
    }

    @DeleteMapping("/sessions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "closeOtherSessions", summary = "Sign out everywhere but here")
    void closeOtherSessions(@AuthenticationPrincipal SignedInAccount me) {
        sessions.closeAllExcept(me.id(), me.session());
    }

    record NameRequest(@NotBlank @Size(max = 200) String name) {}

    record PasswordRequest(
            @NotBlank @Size(max = 1000) String currentPassword,
            @NotBlank @Size(max = 1000) String newPassword) {

        @Override
        public String toString() {
            return "PasswordRequest";
        }
    }

    record DeletionRequest(@NotBlank @Size(max = 1000) String password) {

        @Override
        public String toString() {
            return "DeletionRequest";
        }
    }

    @JsonInclude(Include.NON_NULL)
    record OpenSessionResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,

            @Schema(description = "What the browser says about itself")
            String browser,

            @Schema(requiredMode = RequiredMode.REQUIRED) Instant signedInAt,
            @Schema(requiredMode = RequiredMode.REQUIRED) Instant lastUsedAt,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The one that is asking")
            boolean current) {

        static OpenSessionResponse of(OpenSession session, UUID current) {
            return new OpenSessionResponse(
                    session.id(),
                    session.browser(),
                    session.signedInAt(),
                    session.lastUsedAt(),
                    session.id().equals(current));
        }
    }
}
