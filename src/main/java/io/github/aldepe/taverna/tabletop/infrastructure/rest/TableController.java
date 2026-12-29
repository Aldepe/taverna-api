package io.github.aldepe.taverna.tabletop.infrastructure.rest;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.tabletop.application.LetPlayersDraw;
import io.github.aldepe.taverna.tabletop.application.ReadTable;
import io.github.aldepe.taverna.tabletop.application.ShowHealth;
import io.github.aldepe.taverna.tabletop.application.ShowMap;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.infrastructure.view.HealthRulesView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/v1/campaigns/{campaign}/table", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "table")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it, or there is no such map",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = TabletopProblemResponse.class)))
class TableController {

    private final ReadTable readTable;
    private final ShowMap showMap;
    private final LetPlayersDraw letPlayersDraw;
    private final ShowHealth showHealth;

    TableController(ReadTable readTable, ShowMap showMap, LetPlayersDraw letPlayersDraw, ShowHealth showHealth) {
        this.readTable = readTable;
        this.showMap = showMap;
        this.letPlayersDraw = letPlayersDraw;
        this.showHealth = showHealth;
    }

    @GetMapping
    @Operation(operationId = "getTable", summary = "What the campaign has in front of it")
    @ApiResponse(responseCode = "200")
    TableResponse read(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign) {
        var answer = readTable.execute(new CampaignId(campaign), me.id());
        var table = answer.table();
        return new TableResponse(
                table.map().map(MapId::value).orElse(null),
                table.playersDraw(),
                HealthRulesView.of(table.healthRules()),
                answer.dm(),
                table.stamp());
    }

    @PutMapping("/map")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "showMap", summary = "Put a map on the table, or clear it. Only the DM")
    void show(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @RequestBody ShowMapRequest body) {
        showMap.execute(
                new CampaignId(campaign),
                me.id(),
                Optional.ofNullable(body.map()).map(MapId::new));
    }

    @PutMapping("/drawing")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "letPlayersDraw", summary = "Whether the players can draw. Only the DM")
    void draw(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @Valid @RequestBody PlayersDrawRequest body) {
        letPlayersDraw.execute(new CampaignId(campaign), me.id(), body.allowed());
    }

    @PutMapping("/health")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "showHealth",
            summary = "How much the players see of the health of the others. Only the DM")
    void health(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @Valid @RequestBody HealthRulesView body) {
        showHealth.execute(new CampaignId(campaign), me.id(), body.toRules());
    }

    @JsonInclude(Include.NON_NULL)
    record TableResponse(
            @Schema(description = "Missing while there is no map on the table")
            UUID map,

            @Schema(requiredMode = RequiredMode.REQUIRED) boolean playersDraw,
            @Schema(requiredMode = RequiredMode.REQUIRED) HealthRulesView healthShown,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Whether whoever is asking is the DM")
            boolean dm,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The last change that is in here")
            long stamp) {}

    record ShowMapRequest(
            @Schema(description = "Without one, the table stays empty")
            UUID map) {}

    record PlayersDrawRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            Boolean allowed) {}
}
