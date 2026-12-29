package io.github.aldepe.taverna.story.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.story.domain.PageId;
import io.github.aldepe.taverna.story.domain.SeenPage;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.List;
import java.util.UUID;

@JsonInclude(Include.NON_NULL)
@Schema(description = "A page as whoever asks can read it")
public record PageView(
        @Schema(requiredMode = RequiredMode.REQUIRED) CoverView cover,

        @Schema(
                description =
                        "It goes behind this other one, of the same kind and in the same page. Or it is the first")
        UUID after,

        @Schema(requiredMode = RequiredMode.REQUIRED) List<PieceView> pieces,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "The players who came to a session")
        List<UUID> guests) {

    public static PageView of(SeenPage seen) {
        return new PageView(
                CoverView.of(seen.cover()),
                seen.after().map(PageId::value).orElse(null),
                seen.pieces().stream().map(PieceView::of).toList(),
                seen.guests().stream().map(AccountId::value).sorted().toList());
    }
}
