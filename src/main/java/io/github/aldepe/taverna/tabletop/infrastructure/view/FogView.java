package io.github.aldepe.taverna.tabletop.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.tabletop.domain.Fog;
import io.github.aldepe.taverna.tabletop.domain.Fog.Eyes;
import io.github.aldepe.taverna.tabletop.domain.SeenFog;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.List;
import java.util.UUID;

@JsonInclude(Include.NON_NULL)
@Schema(
        description =
                "What covers a map. A player gets the image in pieces, only with what is clear or dim. The DM sees"
                        + " here what everybody does")
public record FogView(
        @Schema(requiredMode = RequiredMode.REQUIRED, description = "How many pixels of the image each cell has")
        int cell,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "What they have in front of them")
        String clear,

        @Schema(description = "What they know but do not see now. Missing when there is nothing like that")
        String dim,

        @Schema(description = "Only for the DM") BackstageView backstage) {

    public record BackstageView(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "What has been opened by hand for everybody")
            String open,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "What some of the players see besides that")
            List<AsideView> asides,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The characters open it as they go")
            boolean eyes,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Then, each one only sees as far as they can")
            boolean dark) {}

    public record AsideView(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID player,
            @Schema(requiredMode = RequiredMode.REQUIRED) String area) {}

    public static FogView of(SeenFog seen) {
        return new FogView(
                seen.clear().mesh().cell(),
                seen.clear().toText(),
                seen.dim().isEmpty() ? null : seen.dim().toText(),
                seen.backstage().map(FogView::backstageOf).orElse(null));
    }

    private static BackstageView backstageOf(Fog fog) {
        return new BackstageView(
                fog.open().toText(),
                fog.asides().entrySet().stream()
                        .map(aside -> new AsideView(
                                aside.getKey().value(), aside.getValue().toText()))
                        .toList(),
                fog.eyes().isPresent(),
                fog.eyes().filter(Eyes::dark).isPresent());
    }
}
