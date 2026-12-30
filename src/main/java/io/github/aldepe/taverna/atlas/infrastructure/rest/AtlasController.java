package io.github.aldepe.taverna.atlas.infrastructure.rest;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.atlas.application.AddWorldMap;
import io.github.aldepe.taverna.atlas.application.DeleteWorldMap;
import io.github.aldepe.taverna.atlas.application.DrawRoutes;
import io.github.aldepe.taverna.atlas.application.EditWorldMap;
import io.github.aldepe.taverna.atlas.application.PlacePins;
import io.github.aldepe.taverna.atlas.application.ReadAtlas;
import io.github.aldepe.taverna.atlas.application.Travel;
import io.github.aldepe.taverna.atlas.domain.Mark;
import io.github.aldepe.taverna.atlas.domain.Pin;
import io.github.aldepe.taverna.atlas.domain.Route;
import io.github.aldepe.taverna.atlas.domain.RouteId;
import io.github.aldepe.taverna.atlas.domain.SeenWorldMap;
import io.github.aldepe.taverna.atlas.domain.Spot;
import io.github.aldepe.taverna.atlas.domain.WorldMapId;
import io.github.aldepe.taverna.atlas.infrastructure.view.BannerView;
import io.github.aldepe.taverna.atlas.infrastructure.view.PinView;
import io.github.aldepe.taverna.atlas.infrastructure.view.RouteView;
import io.github.aldepe.taverna.atlas.infrastructure.view.WorldMapView;
import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.platform.AttemptLimiter;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.PageId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** The maps to know where things are. The ones to fight on are the other maps. */
@RestController
@RequestMapping(path = "/api/v1/campaigns/{campaign}/atlas", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "atlas")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it, or there is no such map for whoever is asking",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = AtlasProblemResponse.class)))
class AtlasController {

    private static final int MAPS_OF_ONE_ACCOUNT = 60;

    private final ReadAtlas readAtlas;
    private final AddWorldMap addWorldMap;
    private final EditWorldMap editWorldMap;
    private final DeleteWorldMap deleteWorldMap;
    private final PlacePins placePins;
    private final DrawRoutes drawRoutes;
    private final Travel travel;
    private final AttemptLimiter attempts;

    AtlasController(
            ReadAtlas readAtlas,
            AddWorldMap addWorldMap,
            EditWorldMap editWorldMap,
            DeleteWorldMap deleteWorldMap,
            PlacePins placePins,
            DrawRoutes drawRoutes,
            Travel travel,
            AttemptLimiter attempts) {
        this.readAtlas = readAtlas;
        this.addWorldMap = addWorldMap;
        this.editWorldMap = editWorldMap;
        this.deleteWorldMap = deleteWorldMap;
        this.placePins = placePins;
        this.drawRoutes = drawRoutes;
        this.travel = travel;
        this.attempts = attempts;
    }

    @GetMapping
    @Operation(
            operationId = "getAtlas",
            summary = "The maps of the world, with everything on them that whoever asks can see")
    @ApiResponse(responseCode = "200")
    List<OpenWorldMapResponse> read(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign) {
        return readAtlas.execute(new CampaignId(campaign), me.id()).stream()
                .map(OpenWorldMapResponse::of)
                .toList();
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            operationId = "addWorldMap",
            summary = "Upload a map of the world. The players do not see it yet. Only the DM")
    @ApiResponse(responseCode = "201")
    WorldMapCreatedResponse add(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @Valid @RequestPart WorldMapRequest map,
            @RequestPart MultipartFile image,
            @Schema(description = "The same image, small enough for a list") @RequestPart MultipartFile small)
            throws IOException {
        attempts.count("maps of " + me.id(), MAPS_OF_ONE_ACCOUNT);
        var added = addWorldMap.execute(
                new CampaignId(campaign),
                me.id(),
                map.name(),
                Optional.ofNullable(map.place()).map(PageId::new),
                image.getBytes(),
                small.getBytes());
        return new WorldMapCreatedResponse(added.id().value());
    }

    @PutMapping("/{map}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "editWorldMap", summary = "Change what is known about a map, and who sees it. Only the DM")
    void edit(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID map,
            @Valid @RequestBody EditWorldMapRequest body) {
        editWorldMap.execute(
                new CampaignId(campaign),
                new WorldMapId(map),
                me.id(),
                body.name(),
                Optional.ofNullable(body.place()).map(PageId::new),
                Optional.ofNullable(body.kilometres()),
                body.shown(),
                body.version());
    }

    @DeleteMapping("/{map}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "deleteWorldMap",
            summary = "Delete a map. The places that were on it are still in the story. Only the DM")
    void delete(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign, @PathVariable UUID map) {
        deleteWorldMap.execute(new CampaignId(campaign), new WorldMapId(map), me.id());
    }

    @PutMapping("/{map}/pins/{place}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "putPin",
            summary = "Put a place on a map, or move it, or change how it looks. Each one is only once. Only the DM")
    void putPin(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID map,
            @PathVariable UUID place,
            @Valid @RequestBody PinRequest body) {
        var pin = new Pin(new PageId(place), new Spot(body.x(), body.y()), body.mark(), body.size(), body.turn());
        placePins.put(new CampaignId(campaign), new WorldMapId(map), me.id(), pin);
    }

    @DeleteMapping("/{map}/pins/{place}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "takePinOut",
            summary = "Take a place out of a map, with the routes that go there. Only the DM")
    void takePinOut(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID map,
            @PathVariable UUID place) {
        placePins.takeOut(new CampaignId(campaign), new WorldMapId(map), me.id(), new PageId(place));
    }

    @PutMapping("/{map}/routes/{route}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "putRoute",
            summary = "Draw a route between two places of a map, or change it. Only the DM")
    void putRoute(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID map,
            @PathVariable UUID route,
            @Valid @RequestBody RouteRequest body) {
        var drawn = new Route(
                new RouteId(route),
                new PageId(body.from()),
                new PageId(body.to()),
                RouteView.toSpots(body.bends()),
                body.way());
        drawRoutes.put(new CampaignId(campaign), new WorldMapId(map), me.id(), drawn);
    }

    @DeleteMapping("/{map}/routes/{route}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deleteRoute", summary = "Take a route out of a map. Only the DM")
    void deleteRoute(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID map,
            @PathVariable UUID route) {
        drawRoutes.delete(new CampaignId(campaign), new WorldMapId(map), me.id(), new RouteId(route));
    }

    @PutMapping("/{map}/banner")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "travel",
            summary = "The group goes to somewhere on this map, wherever it was. Only the DM",
            description = "With routes, it goes by them, and they have to follow each other from where it is")
    void travel(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID map,
            @Valid @RequestBody TravelRequest body) {
        var where = new CampaignId(campaign);
        var on = new WorldMapId(map);
        if (body.place() == null) {
            travel.to(where, on, me.id(), new Spot(orNowhere(body.x()), orNowhere(body.y())));
        } else {
            var by = body.by() == null ? List.<UUID>of() : body.by();
            travel.to(
                    where,
                    on,
                    me.id(),
                    new PageId(body.place()),
                    by.stream().map(RouteId::new).toList());
        }
    }

    private static double orNowhere(Double number) {
        return number == null ? Double.NaN : number;
    }

    @DeleteMapping("/banner")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "takeBannerAway", summary = "The group is not on any map. Only the DM")
    void stop(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign) {
        travel.stop(new CampaignId(campaign), me.id());
    }

    record WorldMapRequest(
            @NotBlank @Size(max = 200) String name,

            @Schema(description = "The page of the place that this map is of. Without one, it is a bigger map")
            UUID place) {}

    record EditWorldMapRequest(
            @NotBlank @Size(max = 200) String name,

            @Schema(description = "The page of the place that this map is of. Without one, it is a bigger map")
            UUID place,

            @Schema(description = "How many there are from its left side to its right side")
            Double kilometres,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The players can see it")
            boolean shown,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            Integer version) {}

    record WorldMapCreatedResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID id) {}

    record PinRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED) double x,
            @Schema(requiredMode = RequiredMode.REQUIRED) double y,

            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
            Mark mark,

            @Schema(requiredMode = RequiredMode.REQUIRED, minimum = "1", maximum = "3")
            int size,

            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    minimum = "-90",
                    maximum = "90",
                    description = "In degrees. Only the names of the regions need it")
            int turn) {}

    record RouteRequest(
            @NotNull UUID from,
            @NotNull UUID to,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = RouteView.SPOTS)
            @NotNull
            @Size(max = 2 * Route.MAX_BENDS)
            List<@NotNull Double> bends,

            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true, name = "way") @NotNull
            Route.Way way) {}

    record TravelRequest(
            @Schema(description = "One of the places of this map. Without it, somewhere without a name")
            UUID place,

            @Schema(description = "Only when it is not a place")
            Double x,

            @Schema(description = "Only when it is not a place")
            Double y,

            @Schema(description = "The routes to take, in order. Without any, it goes straight there") @Size(max = 200)
            List<@NotNull UUID> by) {}

    @JsonInclude(Include.NON_NULL)
    record OpenWorldMapResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) WorldMapView map,

            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    description = "For a player, only the places that they know and that are not under the fog")
            List<PinView> pins,

            @Schema(requiredMode = RequiredMode.REQUIRED) List<RouteView> routes,

            @Schema(description = "Missing when the group is not on this map")
            BannerView banner) {

        static OpenWorldMapResponse of(SeenWorldMap seen) {
            return new OpenWorldMapResponse(
                    WorldMapView.of(seen.map()),
                    seen.pins().stream().map(PinView::of).toList(),
                    seen.routes().stream().map(RouteView::of).toList(),
                    seen.banner().map(BannerView::of).orElse(null));
        }
    }
}
