package io.github.aldepe.taverna.story.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.platform.EmblemView;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.story.domain.PageKind;
import io.github.aldepe.taverna.story.domain.PageStatus;
import io.github.aldepe.taverna.story.domain.SeenCover;
import io.github.aldepe.taverna.story.domain.Weather;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Whoever cannot know something about a page does not get it. */
@JsonInclude(Include.NON_NULL)
public record CoverView(
        @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,

        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
        PageKind kind,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "For a player, the one that the DM has chosen")
        String title,

        @Schema(description = "The one of a person is one of the images of the tokens")
        UUID picture,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "What has to stay in sight of it")
        FocusView focus,

        @Schema(description = "The page where this one is, if whoever asks knows it")
        UUID parent,

        @Schema(enumAsRef = true, description = "For a player, only how a quest is going and whether a session is over")
        PageStatus status,

        @Schema(enumAsRef = true, description = "Only in a scene")
        Weather weather,

        @Schema(description = "The day of a session") LocalDate heldOn,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "How many of its goals or tasks are done")
        int done,

        @Schema(requiredMode = RequiredMode.REQUIRED) int steps,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Only some of the players know it, and this is one")
        boolean aside,

        @Schema(description = "When it was shown for the last time to somebody new")
        Instant since,

        @Schema(description = "Where its sheet is in the catalogue, if whoever asks can read it")
        UUID entry,

        @Schema(description = "The drawing of a monster") EmblemView emblem,
        @Schema(description = "Only for the DM") BackstageView backstage) {

    @Schema(description = "In hundredths, from the top left corner")
    public record FocusView(
            @Schema(requiredMode = RequiredMode.REQUIRED) int x,
            @Schema(requiredMode = RequiredMode.REQUIRED) int y) {}

    @JsonInclude(Include.NON_NULL)
    @Schema(name = "CoverBackstageView")
    public record BackstageView(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Empty when they know it by the same one")
            String playersTitle,

            @Schema(requiredMode = RequiredMode.REQUIRED) List<String> tags,
            @Schema(description = "Where a scene is played") UUID map,
            @Schema(requiredMode = RequiredMode.REQUIRED) ReadersView readers,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "To send back when it is edited")
            int version) {}

    public static CoverView of(SeenCover seen) {
        return new CoverView(
                seen.id().value(),
                seen.kind(),
                seen.title(),
                seen.picture().map(ImageId::value).orElse(null),
                new FocusView(seen.focus().x(), seen.focus().y()),
                seen.parent().map(PageId::value).orElse(null),
                seen.status().orElse(null),
                seen.weather().orElse(null),
                seen.heldOn().orElse(null),
                seen.done(),
                seen.steps(),
                seen.aside(),
                seen.since().orElse(null),
                seen.entry().map(EntryId::value).orElse(null),
                seen.emblem().map(EmblemView::of).orElse(null),
                seen.backstage()
                        .map(it -> new BackstageView(
                                it.playersTitle(),
                                it.tags(),
                                it.map().map(MapId::value).orElse(null),
                                ReadersView.of(it.readers()),
                                it.version()))
                        .orElse(null));
    }
}
