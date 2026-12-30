package io.github.aldepe.taverna.atlas.infrastructure.live;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonSubTypes.Type;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import io.github.aldepe.taverna.atlas.domain.AtlasNews;
import io.github.aldepe.taverna.atlas.domain.AtlasNews.WorldMapGone;
import io.github.aldepe.taverna.atlas.domain.AtlasNews.WorldMapNews;
import io.github.aldepe.taverna.atlas.domain.RouteId;
import io.github.aldepe.taverna.atlas.infrastructure.view.BannerView;
import io.github.aldepe.taverna.atlas.infrastructure.view.PinView;
import io.github.aldepe.taverna.atlas.infrastructure.view.RouteView;
import io.github.aldepe.taverna.atlas.infrastructure.view.WorldMapView;
import io.github.aldepe.taverna.shared.PageId;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.List;
import java.util.UUID;

/** What happens on the maps of the world, as the person who receives it can see it. */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
    @Type(value = AtlasMessage.WorldMapMessage.class, name = "WORLD_MAP"),
    @Type(value = AtlasMessage.WorldMapGoneMessage.class, name = "WORLD_MAP_GONE")
})
sealed interface AtlasMessage {

    static AtlasMessage of(AtlasNews news) {
        return switch (news) {
            case WorldMapGone(var map) -> new WorldMapGoneMessage(map.value());
            case WorldMapNews it ->
                new WorldMapMessage(
                        it.id().value(),
                        it.map().map(WorldMapView::of).orElse(null),
                        it.pins().stream().map(PinView::of).toList(),
                        it.pinsGone().stream().map(PageId::value).toList(),
                        it.routes().stream().map(RouteView::of).toList(),
                        it.routesGone().stream().map(RouteId::value).toList(),
                        it.banner().map(BannerView::of).orElse(null),
                        it.bannerGone(),
                        RouteView.numbersOf(it.way()));
        };
    }

    @JsonInclude(Include.NON_NULL)
    @Schema(
            description = "Something is different in a map of the world. Only what is new or different comes, as it is"
                    + " now for whoever receives it")
    record WorldMapMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,

            @Schema(description = "Missing when the map itself is the same. When it is new, it always comes")
            WorldMapView map,

            @Schema(requiredMode = RequiredMode.REQUIRED) List<PinView> pins,
            @Schema(requiredMode = RequiredMode.REQUIRED) List<UUID> pinsGone,
            @Schema(requiredMode = RequiredMode.REQUIRED) List<RouteView> routes,
            @Schema(requiredMode = RequiredMode.REQUIRED) List<UUID> routesGone,

            @Schema(description = "Missing when the group is where it was")
            BannerView banner,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The group is not on this map any more")
            boolean bannerGone,

            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    description = "By where the group has come. " + RouteView.SPOTS)
            List<Double> way)
            implements AtlasMessage {}

    @Schema(description = "It has been deleted, or whoever receives this cannot see it any more")
    record WorldMapGoneMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID id) implements AtlasMessage {}
}
