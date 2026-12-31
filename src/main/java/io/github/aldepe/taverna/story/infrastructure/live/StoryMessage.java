package io.github.aldepe.taverna.story.infrastructure.live;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonSubTypes.Type;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import io.github.aldepe.taverna.story.domain.PieceId;
import io.github.aldepe.taverna.story.domain.StoryNews;
import io.github.aldepe.taverna.story.domain.StoryNews.NoteGone;
import io.github.aldepe.taverna.story.domain.StoryNews.NoteSeen;
import io.github.aldepe.taverna.story.domain.StoryNews.PageGone;
import io.github.aldepe.taverna.story.domain.StoryNews.PageSeen;
import io.github.aldepe.taverna.story.domain.StoryNews.StageSeen;
import io.github.aldepe.taverna.story.domain.StoryNews.TieGone;
import io.github.aldepe.taverna.story.domain.StoryNews.TieSeen;
import io.github.aldepe.taverna.story.infrastructure.view.NoteView;
import io.github.aldepe.taverna.story.infrastructure.view.PageView;
import io.github.aldepe.taverna.story.infrastructure.view.StageView;
import io.github.aldepe.taverna.story.infrastructure.view.TieView;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.List;
import java.util.UUID;

/** What happens in the story, as the person who receives it can see it. */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
    @Type(value = StoryMessage.PageMessage.class, name = "PAGE"),
    @Type(value = StoryMessage.PageGoneMessage.class, name = "PAGE_GONE"),
    @Type(value = StoryMessage.StageMessage.class, name = "STAGE"),
    @Type(value = StoryMessage.NoteMessage.class, name = "NOTE"),
    @Type(value = StoryMessage.NoteGoneMessage.class, name = "NOTE_GONE"),
    @Type(value = StoryMessage.TieMessage.class, name = "TIE"),
    @Type(value = StoryMessage.TieGoneMessage.class, name = "TIE_GONE")
})
sealed interface StoryMessage {

    static StoryMessage of(StoryNews news) {
        return switch (news) {
            case PageSeen(var page, var isNew, var newPieces) ->
                new PageMessage(
                        PageView.of(page),
                        isNew,
                        newPieces.stream().map(PieceId::value).toList());
            case PageGone(var page) -> new PageGoneMessage(page.value());
            case StageSeen(var stage) -> new StageMessage(StageView.of(stage));
            case NoteSeen(var note) -> new NoteMessage(NoteView.of(note));
            case NoteGone(var note) -> new NoteGoneMessage(note.value());
            case TieSeen(var tie) -> new TieMessage(TieView.of(tie));
            case TieGone(var tie) -> new TieGoneMessage(tie.value());
        };
    }

    @Schema(
            description = "Something is different in a page. It comes whole and as it is now for whoever receives it. "
                    + "They come in order, so the last one is always the good one")
    record PageMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) PageView page,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Whoever receives this did not know this page")
            boolean isNew,

            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    description = "The pieces that whoever receives this had not seen until now")
            List<UUID> newPieces)
            implements StoryMessage {}

    @Schema(description = "It has been deleted, or whoever receives this cannot see it any more")
    record PageGoneMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID page) implements StoryMessage {}

    @Schema(description = "There is another scene on the screen, or none, or a session has begun or is over")
    record StageMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) StageView stage) implements StoryMessage {}

    record NoteMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) NoteView note) implements StoryMessage {}

    record TieMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) TieView tie) implements StoryMessage {}

    @Schema(description = "It has been deleted, or it is not for whoever receives this any more")
    record TieGoneMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID tie) implements StoryMessage {}

    @Schema(description = "It has been deleted, or it is not shared any more")
    record NoteGoneMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID note) implements StoryMessage {}
}
