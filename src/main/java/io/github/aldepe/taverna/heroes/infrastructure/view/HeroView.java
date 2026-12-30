package io.github.aldepe.taverna.heroes.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.heroes.domain.OpenHero;
import io.github.aldepe.taverna.heroes.domain.SeenHero;
import io.github.aldepe.taverna.heroes.infrastructure.view.HeroNumbersView.ClassLevelsView;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.List;
import java.util.UUID;

@JsonInclude(Include.NON_NULL)
@Schema(
        description =
                "A character with a sheet. Its name, its medal, its points and its states are in the character with the"
                        + " same id")
public record HeroView(
        @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = RequiredMode.REQUIRED) int level,
        @Schema(requiredMode = RequiredMode.REQUIRED) List<ClassLevelsView> classes,

        @Schema(description = "Only for whoever plays with it and for the DM")
        WholeHeroView whole) {

    public record WholeHeroView(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "To send back when it is edited")
            int version,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The level that the DM lets them have")
            int granted,

            @Schema(requiredMode = RequiredMode.REQUIRED) BuildView build,
            @Schema(requiredMode = RequiredMode.REQUIRED) PlayView play,
            @Schema(requiredMode = RequiredMode.REQUIRED) HeroNumbersView numbers,
            @Schema(requiredMode = RequiredMode.REQUIRED) List<CompanionView> companions) {

        static WholeHeroView of(OpenHero it) {
            return new WholeHeroView(
                    it.hero().version(),
                    it.hero().granted(),
                    BuildView.of(it.hero().build()),
                    PlayView.of(it.hero().play()),
                    HeroNumbersView.of(it.reckoning()),
                    it.companions().stream()
                            .map(one -> new CompanionView(
                                    one.id().value(), one.entry().value()))
                            .toList());
        }
    }

    @Schema(description = "Somebody who goes with them. It is another of the characters")
    public record CompanionView(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Which monster it is")
            UUID entry) {}

    public static HeroView of(SeenHero seen) {
        return new HeroView(
                seen.id().value(),
                seen.level(),
                seen.classes().stream().map(ClassLevelsView::of).toList(),
                seen.whole().map(WholeHeroView::of).orElse(null));
    }
}
