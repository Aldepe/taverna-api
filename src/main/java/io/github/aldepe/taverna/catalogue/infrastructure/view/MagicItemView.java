package io.github.aldepe.taverna.catalogue.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.catalogue.domain.MagicItem;
import io.github.aldepe.taverna.catalogue.domain.MagicItemCategory;
import io.github.aldepe.taverna.catalogue.domain.Rarity;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.Objects;

@JsonInclude(Include.NON_NULL)
public record MagicItemView(
        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
        MagicItemCategory category,

        @Schema(description = "Which weapons or which armours it can be")
        String only,

        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
        Rarity rarity,

        @Schema(description = "When there are several, the one that each of them has")
        String rarities,

        @Schema(description = "Missing when it does not need it. It can say who is able to")
        String attunement,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "With a few marks of Markdown, and tables")
        String text) {

    public static MagicItemView of(MagicItem item) {
        return new MagicItemView(
                item.category(),
                orNothing(item.only()),
                item.rarity(),
                orNothing(item.rarities()),
                orNothing(item.attunement()),
                item.text());
    }

    private static String orNothing(String text) {
        return text.isEmpty() ? null : text;
    }

    public MagicItem toMagicItem() {
        return new MagicItem(
                category,
                Objects.requireNonNullElse(only, ""),
                rarity,
                Objects.requireNonNullElse(rarities, ""),
                Objects.requireNonNullElse(attunement, ""),
                text);
    }
}
