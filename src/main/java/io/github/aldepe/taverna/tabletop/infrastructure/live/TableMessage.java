package io.github.aldepe.taverna.tabletop.infrastructure.live;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonSubTypes.Type;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.tabletop.domain.BlowKind;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.DrawingAdded;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.DrawingsErased;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.MapChanged;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.PlacePointed;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TableChanged;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TokenGone;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TokenHeld;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TokenLetGo;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.WallsBuilt;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.WallsGone;
import io.github.aldepe.taverna.tabletop.domain.TableNews;
import io.github.aldepe.taverna.tabletop.domain.TableNews.CharacterGone;
import io.github.aldepe.taverna.tabletop.domain.TableNews.CharacterSeen;
import io.github.aldepe.taverna.tabletop.domain.TableNews.CombatSeen;
import io.github.aldepe.taverna.tabletop.domain.TableNews.FogSeen;
import io.github.aldepe.taverna.tabletop.domain.TableNews.TokenSeen;
import io.github.aldepe.taverna.tabletop.domain.WallId;
import io.github.aldepe.taverna.tabletop.infrastructure.view.CombatView;
import io.github.aldepe.taverna.tabletop.infrastructure.view.CreatureView;
import io.github.aldepe.taverna.tabletop.infrastructure.view.DrawingView;
import io.github.aldepe.taverna.tabletop.infrastructure.view.FogView;
import io.github.aldepe.taverna.tabletop.infrastructure.view.GridView;
import io.github.aldepe.taverna.tabletop.infrastructure.view.HealthRulesView;
import io.github.aldepe.taverna.tabletop.infrastructure.view.TokenView;
import io.github.aldepe.taverna.tabletop.infrastructure.view.WallView;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.List;
import java.util.UUID;

/** What happens on the table, as the person who receives it can see it. The ones with a stamp are saved. */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
    @Type(value = TableMessage.TableChangedMessage.class, name = "TABLE"),
    @Type(value = TableMessage.MapChangedMessage.class, name = "MAP"),
    @Type(value = TableMessage.CharacterMessage.class, name = "CHARACTER"),
    @Type(value = TableMessage.CharacterGoneMessage.class, name = "CHARACTER_GONE"),
    @Type(value = TableMessage.TokenMessage.class, name = "TOKEN"),
    @Type(value = TableMessage.TokenGoneMessage.class, name = "TOKEN_GONE"),
    @Type(value = TableMessage.TokenHeldMessage.class, name = "TOKEN_HELD"),
    @Type(value = TableMessage.TokenLetGoMessage.class, name = "TOKEN_LET_GO"),
    @Type(value = TableMessage.CombatMessage.class, name = "COMBAT"),
    @Type(value = TableMessage.DrawingMessage.class, name = "DRAWING"),
    @Type(value = TableMessage.DrawingsGoneMessage.class, name = "DRAWINGS_GONE"),
    @Type(value = TableMessage.FogMessage.class, name = "FOG"),
    @Type(value = TableMessage.WallsMessage.class, name = "WALLS"),
    @Type(value = TableMessage.WallsGoneMessage.class, name = "WALLS_GONE"),
    @Type(value = TableMessage.PointedMessage.class, name = "POINTED")
})
sealed interface TableMessage {

    static TableMessage of(TableNews news) {
        return switch (news) {
            case TableChanged(var table) ->
                new TableChangedMessage(
                        table.stamp(),
                        table.map().map(MapId::value).orElse(null),
                        table.playersDraw(),
                        HealthRulesView.of(table.healthRules()));
            case MapChanged(var open, var stamp) ->
                new MapChangedMessage(
                        idOf(open.id()),
                        stamp,
                        open.map().name(),
                        GridView.of(open.map().grid()),
                        open.map().version());
            case CharacterSeen(var stamp, var character) -> new CharacterMessage(stamp, CreatureView.of(character));
            case CharacterGone(var stamp, var character) -> new CharacterGoneMessage(stamp, character.value());
            case TokenSeen(var map, var stamp, var by, var token, var blow) ->
                new TokenMessage(
                        idOf(map.id()),
                        stamp,
                        by.value(),
                        TokenView.of(token),
                        blow.map(it -> new BlowView(it.kind(), it.amount().orElse(null)))
                                .orElse(null));
            case TokenGone(var map, var stamp, var by, var token) ->
                new TokenGoneMessage(
                        idOf(map.id()), stamp, by.value(), token.id().value());
            case TokenHeld(var map, var by, var token, var at) ->
                new TokenHeldMessage(idOf(map.id()), by.value(), token.id().value(), at.x(), at.y());
            case TokenLetGo(var map, var token) ->
                new TokenLetGoMessage(idOf(map.id()), token.id().value());
            case CombatSeen(var map, var stamp, var combat) ->
                new CombatMessage(
                        idOf(map.id()), stamp, combat.map(CombatView::of).orElse(null));
            case DrawingAdded(var map, var stamp, var drawing) ->
                new DrawingMessage(idOf(map.id()), stamp, DrawingView.of(drawing));
            case DrawingsErased(var map, var stamp, var drawings) ->
                new DrawingsGoneMessage(
                        idOf(map.id()),
                        stamp,
                        drawings.stream().map(drawing -> drawing.id().value()).toList());
            case FogSeen(var map, var stamp, var fog) ->
                new FogMessage(idOf(map.id()), stamp, fog.map(FogView::of).orElse(null));
            case WallsBuilt(var map, var stamp, var walls) ->
                new WallsMessage(
                        idOf(map.id()), stamp, walls.stream().map(WallView::of).toList());
            case WallsGone(var map, var stamp, var walls) ->
                new WallsGoneMessage(
                        idOf(map.id()), stamp, walls.stream().map(WallId::value).toList());
            case PlacePointed(var map, var by, var at) ->
                new PointedMessage(idOf(map.id()), by.value(), at.x(), at.y());
        };
    }

    private static UUID idOf(MapId map) {
        return map.value();
    }

    @JsonInclude(Include.NON_NULL)
    @Schema(description = "There is another map on the table, or none, or the DM has changed what is allowed")
    record TableChangedMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) long stamp,

            @Schema(description = "Missing when there is none")
            UUID map,

            @Schema(requiredMode = RequiredMode.REQUIRED) boolean playersDraw,
            @Schema(requiredMode = RequiredMode.REQUIRED) HealthRulesView healthShown)
            implements TableMessage {}

    @Schema(description = "The map has another name or another grid")
    record MapChangedMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID map,
            @Schema(requiredMode = RequiredMode.REQUIRED) long stamp,
            @Schema(requiredMode = RequiredMode.REQUIRED) String name,
            @Schema(requiredMode = RequiredMode.REQUIRED) GridView grid,
            @Schema(requiredMode = RequiredMode.REQUIRED) int version)
            implements TableMessage {}

    @Schema(
            description =
                    "One of the characters of the campaign, as whoever receives it can see it. If it was not there, it"
                            + " is new. It comes also when it is on no map")
    record CharacterMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) long stamp,
            @Schema(requiredMode = RequiredMode.REQUIRED) CreatureView character)
            implements TableMessage {}

    @Schema(description = "It has been deleted, or it is not a character any more")
    record CharacterGoneMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) long stamp,
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID character)
            implements TableMessage {}

    @JsonInclude(Include.NON_NULL)
    @Schema(description = "A token as it is now, with its creature. If it was not there, it is new")
    record TokenMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID map,
            @Schema(requiredMode = RequiredMode.REQUIRED) long stamp,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The account that has done it")
            UUID by,

            @Schema(requiredMode = RequiredMode.REQUIRED) TokenView token,

            @Schema(description = "Only when this is what has changed it")
            BlowView blow)
            implements TableMessage {}

    @JsonInclude(Include.NON_NULL)
    record BlowView(
            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
            BlowKind kind,

            @Schema(description = "Missing for whoever does not see the numbers of its health")
            Integer amount) {}

    @Schema(description = "It has been taken away, or whoever receives this cannot see it any more")
    record TokenGoneMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID map,
            @Schema(requiredMode = RequiredMode.REQUIRED) long stamp,
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID by,
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID token)
            implements TableMessage {}

    @Schema(description = "Somebody has it in the hand, and by now it is there")
    record TokenHeldMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID map,
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID by,
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID token,
            @Schema(requiredMode = RequiredMode.REQUIRED) double x,
            @Schema(requiredMode = RequiredMode.REQUIRED) double y)
            implements TableMessage {}

    @Schema(description = "Nobody has it in the hand. It is where the last message with a stamp said")
    record TokenLetGoMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID map,
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID token)
            implements TableMessage {}

    @JsonInclude(Include.NON_NULL)
    @Schema(description = "A combat has begun, has ended or is different")
    record CombatMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID map,
            @Schema(requiredMode = RequiredMode.REQUIRED) long stamp,

            @Schema(description = "All of it, as it is now. Missing when it has ended")
            CombatView combat)
            implements TableMessage {}

    record DrawingMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID map,
            @Schema(requiredMode = RequiredMode.REQUIRED) long stamp,
            @Schema(requiredMode = RequiredMode.REQUIRED) DrawingView drawing)
            implements TableMessage {}

    record DrawingsGoneMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID map,
            @Schema(requiredMode = RequiredMode.REQUIRED) long stamp,
            @Schema(requiredMode = RequiredMode.REQUIRED) List<UUID> drawings)
            implements TableMessage {}

    @JsonInclude(Include.NON_NULL)
    @Schema(description = "The fog of the map is different for whoever receives this")
    record FogMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID map,
            @Schema(requiredMode = RequiredMode.REQUIRED) long stamp,

            @Schema(description = "All of it, as it is now. Missing when it has been taken away")
            FogView fog)
            implements TableMessage {}

    @Schema(description = "There are new walls, or a door has been opened or closed. Only the DM gets it")
    record WallsMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID map,
            @Schema(requiredMode = RequiredMode.REQUIRED) long stamp,
            @Schema(requiredMode = RequiredMode.REQUIRED) List<WallView> walls)
            implements TableMessage {}

    record WallsGoneMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID map,
            @Schema(requiredMode = RequiredMode.REQUIRED) long stamp,
            @Schema(requiredMode = RequiredMode.REQUIRED) List<UUID> walls)
            implements TableMessage {}

    @Schema(description = "Somebody wants the others to look there")
    record PointedMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID map,
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID by,
            @Schema(requiredMode = RequiredMode.REQUIRED) double x,
            @Schema(requiredMode = RequiredMode.REQUIRED) double y)
            implements TableMessage {}
}
