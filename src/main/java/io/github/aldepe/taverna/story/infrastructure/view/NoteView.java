package io.github.aldepe.taverna.story.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.story.domain.PageId;
import io.github.aldepe.taverna.story.domain.SeenNote;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.time.Instant;
import java.util.UUID;

@JsonInclude(Include.NON_NULL)
public record NoteView(
        @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = RequiredMode.REQUIRED) UUID author,

        @Schema(description = "The page it is about, if whoever asks knows it")
        UUID page,

        @Schema(requiredMode = RequiredMode.REQUIRED) String title,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "With the same marks as the pieces of a page")
        String text,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Everybody at the table can read it and change it")
        boolean shared,

        @Schema(description = "Missing when that account does not exist any more")
        UUID changedBy,

        @Schema(requiredMode = RequiredMode.REQUIRED) Instant changedAt,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "To send back when it is edited")
        int version) {

    public static NoteView of(SeenNote seen) {
        return new NoteView(
                seen.id().value(),
                seen.author().value(),
                seen.page().map(PageId::value).orElse(null),
                seen.title(),
                seen.text().value(),
                seen.shared(),
                seen.changedBy().map(AccountId::value).orElse(null),
                seen.changedAt(),
                seen.version());
    }
}
