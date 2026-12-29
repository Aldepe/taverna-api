package io.github.aldepe.taverna.story.infrastructure.view;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.story.domain.Readers;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Schema(description = "Who has been shown something. Without anybody, only the DM knows about it")
public record ReadersView(
        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Also whoever comes to the campaign later")
        boolean everybody,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "When it is not everybody: only these players")
        @NotNull
        @Size(max = 100)
        List<@NotNull UUID> players) {

    static ReadersView of(Readers readers) {
        return new ReadersView(
                readers.everybody(),
                readers.some().stream().map(AccountId::value).sorted().toList());
    }

    public Set<AccountId> some() {
        return players.stream().map(AccountId::new).collect(Collectors.toSet());
    }
}
