package io.github.aldepe.taverna.story.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.story.domain.SeenTie;
import io.github.aldepe.taverna.story.domain.StoryProblem;
import io.github.aldepe.taverna.story.domain.TieEnd;
import io.github.aldepe.taverna.story.domain.TieEnd.AtCharacter;
import io.github.aldepe.taverna.story.domain.TieEnd.AtPage;
import io.github.aldepe.taverna.story.domain.TieKind;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.UUID;

@JsonInclude(Include.NON_NULL)
@Schema(description = "What something has to do with something else")
public record TieView(
        @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = RequiredMode.REQUIRED) TieEndView from,
        @Schema(requiredMode = RequiredMode.REQUIRED) TieEndView to,

        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
        TieKind kind,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "How it reads from the first one to the second one")
        String words,

        @Schema(description = "How it reads the other way round. Missing when it reads the same")
        String back,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Not everybody at the table knows about it")
        boolean aside,

        @Schema(description = "Only for who can change it") TieBackstageView backstage) {

    @JsonInclude(Include.NON_NULL)
    @Schema(description = "Either a page or the character of somebody")
    public record TieEndView(UUID page, UUID character) {

        static TieEndView of(TieEnd end) {
            return new TieEndView(
                    end.aPage().map(PageId::value).orElse(null),
                    end.aCharacter().map(CreatureId::value).orElse(null));
        }

        public TieEnd toEnd() {
            if ((page == null) == (character == null)) {
                throw new RefusedException(StoryProblem.TIE_NOT_VALID);
            }
            return page == null ? new AtCharacter(new CreatureId(character)) : new AtPage(new PageId(page));
        }
    }

    public record TieBackstageView(
            @Schema(requiredMode = RequiredMode.REQUIRED) ReadersView readers,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "To send back when it is edited")
            int version) {}

    public static TieView of(SeenTie seen) {
        return new TieView(
                seen.id().value(),
                TieEndView.of(seen.from()),
                TieEndView.of(seen.to()),
                seen.kind(),
                seen.words(),
                seen.back().isEmpty() ? null : seen.back(),
                seen.aside(),
                seen.backstage()
                        .map(it -> new TieBackstageView(ReadersView.of(it.readers()), it.version()))
                        .orElse(null));
    }
}
