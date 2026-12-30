package io.github.aldepe.taverna.tabletop.infrastructure.rest;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.platform.AttemptLimiter;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.tabletop.application.AddMap;
import io.github.aldepe.taverna.tabletop.application.DeleteMap;
import io.github.aldepe.taverna.tabletop.application.EditMap;
import io.github.aldepe.taverna.tabletop.application.ListMaps;
import io.github.aldepe.taverna.tabletop.application.ReadMap;
import io.github.aldepe.taverna.tabletop.domain.BattleMap;
import io.github.aldepe.taverna.tabletop.domain.SeenMap;
import io.github.aldepe.taverna.tabletop.infrastructure.view.CombatView;
import io.github.aldepe.taverna.tabletop.infrastructure.view.DrawingView;
import io.github.aldepe.taverna.tabletop.infrastructure.view.FogView;
import io.github.aldepe.taverna.tabletop.infrastructure.view.GridView;
import io.github.aldepe.taverna.tabletop.infrastructure.view.TokenView;
import io.github.aldepe.taverna.tabletop.infrastructure.view.WallView;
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

@RestController
@RequestMapping(path = "/api/v1/campaigns/{campaign}/maps", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "maps")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it, or there is no such map for whoever is asking",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = TabletopProblemResponse.class)))
class MapController {

    private static final int MAPS_OF_ONE_ACCOUNT = 60;

    private final ListMaps listMaps;
    private final AddMap addMap;
    private final ReadMap readMap;
    private final EditMap editMap;
    private final DeleteMap deleteMap;
    private final AttemptLimiter attempts;

    MapController(
            ListMaps listMaps,
            AddMap addMap,
            ReadMap readMap,
            EditMap editMap,
            DeleteMap deleteMap,
            AttemptLimiter attempts) {
        this.listMaps = listMaps;
        this.addMap = addMap;
        this.readMap = readMap;
        this.editMap = editMap;
        this.deleteMap = deleteMap;
        this.attempts = attempts;
    }

    @GetMapping
    @Operation(operationId = "listMaps", summary = "The maps of the campaign. Only the DM")
    @ApiResponse(responseCode = "200")
    List<MapSummaryResponse> list(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign) {
        return listMaps.execute(new CampaignId(campaign), me.id()).stream()
                .map(MapSummaryResponse::of)
                .toList();
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "addMap", summary = "Upload a map. The players do not see it yet. Only the DM")
    @ApiResponse(responseCode = "201")
    MapCreatedResponse add(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @Valid @RequestPart MapRequest map,
            @RequestPart MultipartFile image,
            @Schema(description = "The same image, small enough for a list") @RequestPart MultipartFile small)
            throws IOException {
        attempts.count("maps of " + me.id(), MAPS_OF_ONE_ACCOUNT);
        var added = addMap.execute(
                new CampaignId(campaign), me.id(), map.name(), map.grid().toGrid(), image.getBytes(), small.getBytes());
        return new MapCreatedResponse(added.id().value());
    }

    @GetMapping("/{map}")
    @Operation(
            operationId = "getMap",
            summary = "A map with everything on it that whoever asks can see. For a player, only the one on the table")
    @ApiResponse(responseCode = "200")
    MapResponse read(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign, @PathVariable UUID map) {
        return MapResponse.of(readMap.execute(new CampaignId(campaign), new MapId(map), me.id()));
    }

    @PutMapping("/{map}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "editMap", summary = "Change its name and its grid. Only the DM")
    void edit(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID map,
            @Valid @RequestBody EditMapRequest body) {
        editMap.execute(
                new CampaignId(campaign),
                new MapId(map),
                me.id(),
                body.name(),
                body.grid().toGrid(),
                body.version());
    }

    @DeleteMapping("/{map}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deleteMap", summary = "Delete a map with everything on it. Only the DM")
    void delete(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign, @PathVariable UUID map) {
        deleteMap.execute(new CampaignId(campaign), new MapId(map), me.id());
    }

    record MapRequest(
            @NotBlank @Size(max = 200) String name,
            @NotNull @Valid GridView grid) {}

    record EditMapRequest(
            @NotBlank @Size(max = 200) String name,
            @NotNull @Valid GridView grid,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            Integer version) {}

    record MapCreatedResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID id) {}

    record MapSummaryResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
            @Schema(requiredMode = RequiredMode.REQUIRED) String name,
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID image) {

        static MapSummaryResponse of(BattleMap map) {
            return new MapSummaryResponse(
                    map.id().value(), map.name(), map.image().value());
        }
    }

    @JsonInclude(Include.NON_NULL)
    record MapResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
            @Schema(requiredMode = RequiredMode.REQUIRED) String name,
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID image,
            @Schema(requiredMode = RequiredMode.REQUIRED) int width,
            @Schema(requiredMode = RequiredMode.REQUIRED) int height,
            @Schema(requiredMode = RequiredMode.REQUIRED) GridView grid,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "To send back when it is edited")
            int version,

            @Schema(requiredMode = RequiredMode.REQUIRED) List<TokenView> tokens,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "In the order they were drawn")
            List<DrawingView> drawings,

            @Schema(description = "Missing when nobody is fighting, or when whoever asks cannot see anybody who is")
            CombatView combat,

            @Schema(description = "Missing when nothing covers the map")
            FogView fog,

            @Schema(description = "Only for the DM") List<WallView> walls,

            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    description = "The last change that is in here. The ones that arrive with a bigger one go after it")
            long stamp) {

        static MapResponse of(SeenMap seen) {
            var map = seen.map();
            return new MapResponse(
                    map.id().value(),
                    map.name(),
                    map.image().value(),
                    map.width(),
                    map.height(),
                    GridView.of(map.grid()),
                    map.version(),
                    seen.tokens().stream().map(TokenView::of).toList(),
                    seen.drawings().stream().map(DrawingView::of).toList(),
                    seen.combat().map(CombatView::of).orElse(null),
                    seen.fog().map(FogView::of).orElse(null),
                    seen.walls().isEmpty()
                            ? null
                            : seen.walls().stream().map(WallView::of).toList(),
                    seen.stamp());
        }
    }
}
