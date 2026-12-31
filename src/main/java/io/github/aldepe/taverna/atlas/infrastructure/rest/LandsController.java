package io.github.aldepe.taverna.atlas.infrastructure.rest;

import io.github.aldepe.taverna.atlas.application.CoverLands;
import io.github.aldepe.taverna.atlas.application.ReadLand;
import io.github.aldepe.taverna.atlas.domain.WorldMapId;
import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.platform.AreaView;
import io.github.aldepe.taverna.platform.CutImage;
import io.github.aldepe.taverna.shared.CampaignId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** The lands of a map that nobody knows yet. */
@RestController
@RequestMapping("/api/v1/campaigns/{campaign}/atlas/{map}")
@Tag(name = "lands")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it, or there is no such map for whoever is asking",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = AtlasProblemResponse.class)))
class LandsController {

    private final CoverLands coverLands;
    private final ReadLand readLand;

    LandsController(CoverLands coverLands, ReadLand readLand) {
        this.coverLands = coverLands;
        this.readLand = readLand;
    }

    @PutMapping(path = "/pieces", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "cutWorldMap",
            summary = "The image of the map cut in pieces, to cover it. Once is enough. Only the DM",
            description = CutImage.IN_WORDS)
    void cut(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID map,
            @Schema(description = "All of them, one after the other") @RequestPart MultipartFile pieces,
            @Schema(description = "How many bytes each one has") @RequestParam List<Integer> sizes)
            throws IOException {
        coverLands.cut(
                new CampaignId(campaign), new WorldMapId(map), me.id(), CutImage.unpacked(pieces.getBytes(), sizes));
    }

    @GetMapping("/pieces/{column}/{row}")
    @Operation(
            operationId = "getLand",
            summary = "A piece of the image of a map of the world with fog, with only what is known of it")
    @ApiResponse(responseCode = "200", content = @Content(mediaType = "image/*"))
    ResponseEntity<byte[]> piece(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID map,
            @PathVariable int column,
            @PathVariable int row,
            @Schema(description = "A sum of what is known of it, so that the browser can keep it while it is the same")
                    @RequestParam(defaultValue = "")
                    String seen) {
        var land = readLand.execute(new CampaignId(campaign), new WorldMapId(map), me.id(), column, row);
        return CutImage.answer(land.content(), land.print(), seen);
    }

    @PutMapping("/lands")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "coverLands",
            summary =
                    "Cover a map of the world, or change how far the group sees. At the beginning nothing is known. Only"
                            + " the DM")
    void cover(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID map,
            @RequestBody LandsRequest body) {
        coverLands.cover(new CampaignId(campaign), new WorldMapId(map), me.id(), body.reach());
    }

    @DeleteMapping("/lands")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "uncoverLands", summary = "Whoever sees the map sees it whole. Only the DM")
    void takeAway(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign, @PathVariable UUID map) {
        coverLands.takeAway(new CampaignId(campaign), new WorldMapId(map), me.id());
    }

    @PostMapping("/lands")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "exploreLands", summary = "Some lands are known from now on, or they are not. Only the DM")
    void explore(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID map,
            @Valid @RequestBody ExploreRequest body) {
        coverLands.explore(new CampaignId(campaign), new WorldMapId(map), me.id(), body.area(), body.known());
    }

    record LandsRequest(
            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    description = "How many pixels around them the group gets to know when it travels, or 0")
            double reach) {}

    record ExploreRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = AreaView.IN_WORDS)
            @NotNull
            @Size(max = AreaView.LONGEST)
            String area,

            @Schema(requiredMode = RequiredMode.REQUIRED) boolean known) {}
}
