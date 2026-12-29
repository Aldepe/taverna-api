package io.github.aldepe.taverna.identity.infrastructure.rest;

import io.github.aldepe.taverna.identity.domain.Account;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.UUID;

/** What people see about their own account. Nobody else gets the address. */
record AccountResponse(
        @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = RequiredMode.REQUIRED) String email,
        @Schema(requiredMode = RequiredMode.REQUIRED) String name) {

    static AccountResponse of(Account account) {
        return new AccountResponse(account.id().value(), account.email().value(), account.name());
    }
}
