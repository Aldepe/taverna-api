package io.github.aldepe.taverna.tabletop.infrastructure.rest;

import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.Mesh;
import io.github.aldepe.taverna.tabletop.application.CoverMap;
import io.github.aldepe.taverna.tabletop.application.ReadPiece;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/campaigns/{campaign}/maps/{map}")
@Tag(name = "fog")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it, or there is no such map for whoever is asking",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = TabletopProblemResponse.class)))
class FogController {

    /** What is seen of a piece is in its address, so when that changes it is another address. */
    private static final CacheControl FOREVER =
            CacheControl.maxAge(Duration.ofDays(365)).cachePrivate().immutable();

    private final CoverMap coverMap;
    private final ReadPiece readPiece;

    FogController(CoverMap coverMap, ReadPiece readPiece) {
        this.coverMap = coverMap;
        this.readPiece = readPiece;
    }

    @PutMapping(path = "/pieces", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "cutMap",
            summary = "The image of the map cut in pieces, for the fog. Once is enough. Only the DM",
            description =
                    "Each piece is a JPEG of " + Mesh.PIECE + " pixels on each side, or what is left at the end of"
                            + " a row and of a column. They go from left to right and from top to bottom")
    void cut(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID map,
            @Schema(description = "All of them, one after the other") @RequestPart MultipartFile pieces,
            @Schema(description = "How many bytes each one has") @RequestParam List<Integer> sizes)
            throws IOException {
        coverMap.cut(new CampaignId(campaign), new MapId(map), me.id(), unpacked(pieces.getBytes(), sizes));
    }

    /** They come in only one file, because each part of a form has its cost and there can be hundreds of them. */
    private static List<byte[]> unpacked(byte[] all, List<Integer> sizes) {
        var pieces = new ArrayList<byte[]>();
        var from = 0;
        for (int size : sizes) {
            if (size < 1 || size > all.length - from) {
                return List.of();
            }
            pieces.add(Arrays.copyOfRange(all, from, from + size));
            from += size;
        }
        return pieces;
    }

    @GetMapping("/pieces/{column}/{row}")
    @Operation(
            operationId = "getPiece",
            summary = "A piece of the image of a map with fog, with only what whoever asks has seen of it")
    @ApiResponse(responseCode = "200", content = @Content(mediaType = "image/*"))
    ResponseEntity<byte[]> piece(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID map,
            @PathVariable int column,
            @PathVariable int row,
            @Schema(description = "A sum of what is seen of it, so that the browser can keep it while it is the same")
                    @RequestParam(defaultValue = "")
                    String seen) {
        var piece = readPiece.execute(new CampaignId(campaign), new MapId(map), me.id(), column, row);
        return ResponseEntity.ok()
                .cacheControl(piece.print().equals(seen) ? FOREVER : CacheControl.noStore())
                .contentType(MediaType.IMAGE_JPEG)
                .body(piece.content());
    }

    @PutMapping("/fog")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "coverMap",
            summary =
                    "Put fog on a map, or change how it is opened. At the beginning it covers everything. Only the DM")
    void cover(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID map,
            @RequestBody FogRequest body) {
        coverMap.cover(new CampaignId(campaign), new MapId(map), me.id(), body.eyes(), body.dark());
    }

    @DeleteMapping("/fog")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "takeFogAway", summary = "Everybody sees the whole map. Only the DM")
    void takeAway(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign, @PathVariable UUID map) {
        coverMap.takeAway(new CampaignId(campaign), new MapId(map), me.id());
    }

    record FogRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The characters open it as they go")
            boolean eyes,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Then, each one only sees as far as they can")
            boolean dark) {}
}
