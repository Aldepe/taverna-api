package io.github.aldepe.taverna.story.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.story.domain.PageId;
import io.github.aldepe.taverna.story.domain.SeenStage;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

@JsonInclude(Include.NON_NULL)
@Schema(description = "What is going on now")
public record StageView(
        @Schema(description = "The one on the screen of everybody. Without it, they are looking at the map")
        UUID scene,

        @Schema(description = "The one that is being played")
        UUID session) {

    public static StageView of(SeenStage seen) {
        return new StageView(
                seen.scene().map(PageId::value).orElse(null),
                seen.session().map(PageId::value).orElse(null));
    }
}
