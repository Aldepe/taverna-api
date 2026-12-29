package io.github.aldepe.taverna.tabletop.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.tabletop.domain.Token;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.UUID;

@JsonInclude(Include.NON_NULL)
public record TokenView(
        @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = RequiredMode.REQUIRED) String name,

        @Schema(description = "Missing when it only has its letter")
        UUID image,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Its centre, in pixels of the image of the map")
        double x,

        @Schema(requiredMode = RequiredMode.REQUIRED) double y,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "How many squares it takes up on each side")
        double size,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "In degrees, clockwise")
        int rotation,

        @Schema(description = "The account that can move it. When it is missing, only the DM can")
        UUID owner,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Only the DM and its owner see it")
        boolean hidden,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "To send back with each change")
        int version) {

    public static TokenView of(Token token) {
        return new TokenView(
                token.id().value(),
                token.name(),
                token.image().map(ImageId::value).orElse(null),
                token.at().x(),
                token.at().y(),
                token.size(),
                token.rotation(),
                token.owner().map(AccountId::value).orElse(null),
                token.hidden(),
                token.version());
    }
}
