package io.github.aldepe.taverna.failures.infrastructure.rest;

import io.github.aldepe.taverna.failures.application.ReadFailures;
import io.github.aldepe.taverna.failures.application.WriteFailure;
import io.github.aldepe.taverna.failures.domain.Failure;
import io.github.aldepe.taverna.failures.domain.Mishap;
import io.github.aldepe.taverna.failures.domain.Side;
import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.platform.AttemptLimiter;
import io.github.aldepe.taverna.shared.AccountId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/v1/failures", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "failures")
class FailureController {

    /** A page that fails again and again does not have to fill the database. */
    private static final int FROM_ONE_ACCOUNT = 30;

    private final ReadFailures readFailures;
    private final WriteFailure writeFailure;
    private final AttemptLimiter attempts;

    FailureController(ReadFailures readFailures, WriteFailure writeFailure, AttemptLimiter attempts) {
        this.readFailures = readFailures;
        this.writeFailure = writeFailure;
        this.attempts = attempts;
    }

    @GetMapping
    @Operation(
            operationId = "listFailures",
            summary = "What has failed in the last month. Only whoever has Taverna in their PC")
    @ApiResponse(responseCode = "200")
    List<FailureResponse> list(@AuthenticationPrincipal SignedInAccount me) {
        var found = readFailures.execute(me.id());
        return found.failures().stream()
                .map(it -> FailureResponse.of(it, found.names()))
                .toList();
    }

    @PutMapping("/seen")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "markFailuresAsSeen", summary = "They do not ask to be looked at until they happen again")
    void seen(@AuthenticationPrincipal SignedInAccount me) {
        readFailures.markAllAsSeen(me.id());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "tellFailure", summary = "Something has failed in the browser of whoever is asking")
    @ApiResponse(responseCode = "201")
    FailureCodeResponse tell(
            @AuthenticationPrincipal SignedInAccount me,
            @RequestHeader(name = HttpHeaders.USER_AGENT, defaultValue = "") String browser,
            @Valid @RequestBody FailureRequest body) {
        attempts.count("failures of " + me.id(), FROM_ONE_ACCOUNT);
        return new FailureCodeResponse(writeFailure.execute(
                new Mishap(Side.BROWSER, body.doing(), body.message(), body.trace(), browser, Optional.of(me.id()))));
    }

    record FailureRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The page, without its identifiers")
            @NotNull
            @Size(max = Mishap.LONGEST_DOING)
            String doing,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = Mishap.LONGEST_MESSAGE)
            String message,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = Mishap.LONGEST_TRACE)
            String trace) {}

    record FailureCodeResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) String code) {}

    record FailureResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "What people see when it happens to them")
            String code,

            @Schema(requiredMode = RequiredMode.REQUIRED) Side side,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The request, the command or the page")
            String doing,

            @Schema(requiredMode = RequiredMode.REQUIRED) String message,
            @Schema(requiredMode = RequiredMode.REQUIRED) String trace,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Empty when it was not in one")
            String browser,

            @Schema(description = "The last one that it happened to, if they were doing something")
            String who,

            @Schema(requiredMode = RequiredMode.REQUIRED) Instant firstAt,
            @Schema(requiredMode = RequiredMode.REQUIRED) Instant lastAt,
            @Schema(requiredMode = RequiredMode.REQUIRED) int times,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Whether it has been looked at since then")
            boolean seen) {

        static FailureResponse of(Failure failure, Map<AccountId, String> names) {
            var last = failure.last();
            return new FailureResponse(
                    failure.code(),
                    last.side(),
                    last.doing(),
                    last.message(),
                    last.trace(),
                    last.browser(),
                    last.who().map(names::get).orElse(null),
                    failure.firstAt(),
                    failure.lastAt(),
                    failure.times(),
                    failure.seen());
        }
    }
}
