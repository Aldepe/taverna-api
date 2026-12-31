package io.github.aldepe.taverna.tabletop.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.platform.EmblemView;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.tabletop.domain.Bond;
import io.github.aldepe.taverna.tabletop.domain.Creature;
import io.github.aldepe.taverna.tabletop.domain.Light;
import io.github.aldepe.taverna.tabletop.domain.Look;
import io.github.aldepe.taverna.tabletop.domain.SeenCreature;
import io.github.aldepe.taverna.tabletop.domain.Stats;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Whoever cannot know something about it does not get it. */
@JsonInclude(Include.NON_NULL)
public record CreatureView(
        @Schema(requiredMode = RequiredMode.REQUIRED, description = "The web chooses it") @NotNull
        UUID id,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 200)
        String name,

        @Schema(description = "Missing when it has a drawing, or only its letter")
        UUID image,

        @Schema(description = "What is on its medal when there is no image") @Valid
        EmblemView emblem,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "How many squares it takes up on each side")
        double size,

        @Schema(description = "The account that plays with it. When it is missing, only the DM does")
        UUID owner,

        @Schema(description = "Missing when nobody counts it, or when whoever asks cannot know anything about it")
        HealthView health,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Without any points left. Everybody can tell")
        boolean fallen,

        @Schema(description = "It is a character with a whole sheet, and its numbers come from there")
        Boolean hasSheet,

        @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 15)
        List<@NotNull @Valid StateView> states,

        @Schema(enumAsRef = true, description = "What it carries to see in the dark. Everybody can tell")
        Light light,

        @Valid SheetView sheet) {

    public static CreatureView of(SeenCreature seen) {
        return new CreatureView(
                seen.id().value(),
                seen.look().name(),
                seen.look().image().map(ImageId::value).orElse(null),
                seen.look().emblem().map(EmblemView::of).orElse(null),
                seen.look().size(),
                seen.look().owner().map(AccountId::value).orElse(null),
                seen.health().map(HealthView::of).orElse(null),
                seen.fallen(),
                seen.hasSheet() ? true : null,
                seen.states().stream().map(StateView::of).toList(),
                seen.light().orElse(null),
                seen.sheet().map(SheetView::of).orElse(null));
    }

    /** The other way round, for a new one or for one that comes back. */
    public Creature toCreature(CampaignId campaign) {
        var secrets = Optional.ofNullable(sheet).map(SheetView::secrets);
        return new Creature(
                new CreatureId(id),
                campaign,
                look(name, image, emblem, size, owner),
                Optional.ofNullable(health).map(HealthView::toHealth),
                Optional.ofNullable(sheet).map(SheetView::toStats).orElse(Stats.UNKNOWN),
                states.stream().map(StateView::toState).toList(),
                Optional.ofNullable(light),
                secrets.map(SheetView.SecretsView::notes).orElse(""),
                secrets.map(SheetView.SecretsView::shown),
                secrets.map(SheetView.SecretsView::nature).map(NatureView::toNature),
                Bond.NONE,
                0);
    }

    public static Look look(String name, UUID image, EmblemView emblem, double size, UUID owner) {
        return new Look(
                name,
                Optional.ofNullable(image).map(ImageId::new),
                Optional.ofNullable(emblem).map(EmblemView::toEmblem),
                size,
                Optional.ofNullable(owner).map(AccountId::new));
    }
}
