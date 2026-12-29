package io.github.aldepe.taverna.story.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.story.domain.PageId;
import io.github.aldepe.taverna.story.domain.PieceKind;
import io.github.aldepe.taverna.story.domain.SeenPiece;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.time.Instant;
import java.util.UUID;

@JsonInclude(Include.NON_NULL)
public record PieceView(
        @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,

        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
        PieceKind kind,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Of a secret, a goal, a task or a picture")
        String title,

        @Schema(
                requiredMode = RequiredMode.REQUIRED,
                description = "With a few marks: **bold**, *italics*, \"## \" for a heading, \"- \" and \"1. \" for "
                        + "lists, and [a name](page:its identifier). A bar in front of a mark makes it a normal letter")
        String text,

        @Schema(description = "The page that a link leads to")
        UUID link,

        UUID picture,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Of a goal, a task, or a scene of a session")
        boolean done,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Only some of the players see it, and this is one")
        boolean aside,

        @Schema(
                description =
                        "When it was shown for the last time to somebody new. In the cinema they go in this order")
        Instant since,

        @Schema(description = "Only for the DM") BackstageView backstage) {

    @Schema(name = "PieceBackstageView")
    public record BackstageView(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "When it comes")
            String cue,

            @Schema(requiredMode = RequiredMode.REQUIRED) ReadersView readers,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "To send back when it is edited")
            int version) {}

    static PieceView of(SeenPiece seen) {
        return new PieceView(
                seen.id().value(),
                seen.kind(),
                seen.title(),
                seen.text().value(),
                seen.link().map(PageId::value).orElse(null),
                seen.picture().map(ImageId::value).orElse(null),
                seen.done(),
                seen.aside(),
                seen.since().orElse(null),
                seen.backstage()
                        .map(it -> new BackstageView(it.cue(), ReadersView.of(it.readers()), it.version()))
                        .orElse(null));
    }
}
