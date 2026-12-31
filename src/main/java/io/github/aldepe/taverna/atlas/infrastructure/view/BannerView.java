package io.github.aldepe.taverna.atlas.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.atlas.domain.Banner;
import io.github.aldepe.taverna.shared.PageId;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.UUID;

@JsonInclude(Include.NON_NULL)
@Schema(description = "Where the group is")
public record BannerView(
        @Schema(requiredMode = RequiredMode.REQUIRED) double x,
        @Schema(requiredMode = RequiredMode.REQUIRED) double y,

        @Schema(description = "Missing between two places, and when whoever asks does not know this one")
        UUID place) {

    public static BannerView of(Banner banner) {
        return new BannerView(
                banner.at().x(),
                banner.at().y(),
                banner.place().map(PageId::value).orElse(null));
    }
}
