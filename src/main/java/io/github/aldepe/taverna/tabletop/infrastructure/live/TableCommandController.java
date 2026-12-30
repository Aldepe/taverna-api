package io.github.aldepe.taverna.tabletop.infrastructure.live;

import static java.util.stream.Collectors.toSet;

import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.live.DeviceGone;
import io.github.aldepe.taverna.live.Done;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.tabletop.application.BuildWalls;
import io.github.aldepe.taverna.tabletop.application.CarryLight;
import io.github.aldepe.taverna.tabletop.application.Draw;
import io.github.aldepe.taverna.tabletop.application.Draw.NewDrawing;
import io.github.aldepe.taverna.tabletop.application.EditCreature;
import io.github.aldepe.taverna.tabletop.application.Erase;
import io.github.aldepe.taverna.tabletop.application.HandsPort.Hand;
import io.github.aldepe.taverna.tabletop.application.HideToken;
import io.github.aldepe.taverna.tabletop.application.HoldToken;
import io.github.aldepe.taverna.tabletop.application.MoveToken;
import io.github.aldepe.taverna.tabletop.application.OpenPlaces;
import io.github.aldepe.taverna.tabletop.application.PointAt;
import io.github.aldepe.taverna.tabletop.application.PutToken;
import io.github.aldepe.taverna.tabletop.application.PutToken.NewToken;
import io.github.aldepe.taverna.tabletop.application.RemoveToken;
import io.github.aldepe.taverna.tabletop.application.TurnToken;
import io.github.aldepe.taverna.tabletop.domain.DrawingId;
import io.github.aldepe.taverna.tabletop.domain.Ink;
import io.github.aldepe.taverna.tabletop.domain.Point;
import io.github.aldepe.taverna.tabletop.domain.Stats;
import io.github.aldepe.taverna.tabletop.domain.WallId;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.BuildCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.CarryLightCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.CarryTokenCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.CoverCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.DemolishCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.DrawCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.EditCreatureCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.EraseCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.EraseEverythingCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.HideTokenCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.LetGoTokenCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.MoveTokenCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.OpenDoorCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.PointCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.PutTokenCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.RemoveTokenCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.ShowHealthCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.TakeTokenCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.TurnTokenCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.UncoverCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.WriteNotesCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.WriteNumbersCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.view.CreatureView;
import io.github.aldepe.taverna.tabletop.infrastructure.view.DrawingView;
import io.github.aldepe.taverna.tabletop.infrastructure.view.WallView;
import jakarta.validation.Valid;
import java.util.Optional;
import java.util.UUID;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;

/** Takes each command to its use case, which is the one that decides whether this person can do it. */
@Controller
class TableCommandController implements DeviceGone {

    private final PutToken putToken;
    private final HideToken hideToken;
    private final TurnToken turnToken;
    private final RemoveToken removeToken;
    private final HoldToken holdToken;
    private final MoveToken moveToken;
    private final EditCreature editCreature;
    private final Draw draw;
    private final Erase erase;
    private final PointAt pointAt;
    private final CarryLight carryLight;
    private final OpenPlaces openPlaces;
    private final BuildWalls buildWalls;

    TableCommandController(
            PutToken putToken,
            HideToken hideToken,
            TurnToken turnToken,
            RemoveToken removeToken,
            HoldToken holdToken,
            MoveToken moveToken,
            EditCreature editCreature,
            Draw draw,
            Erase erase,
            PointAt pointAt,
            CarryLight carryLight,
            OpenPlaces openPlaces,
            BuildWalls buildWalls) {
        this.putToken = putToken;
        this.hideToken = hideToken;
        this.turnToken = turnToken;
        this.removeToken = removeToken;
        this.holdToken = holdToken;
        this.moveToken = moveToken;
        this.editCreature = editCreature;
        this.draw = draw;
        this.erase = erase;
        this.pointAt = pointAt;
        this.carryLight = carryLight;
        this.openPlaces = openPlaces;
        this.buildWalls = buildWalls;
    }

    @MessageMapping("/campaigns/{campaign}/maps/{map}")
    Done handle(
            @AuthenticationPrincipal SignedInAccount me,
            @Header(SimpMessageHeaderAccessor.SESSION_ID_HEADER) String device,
            @DestinationVariable("campaign") UUID campaignId,
            @DestinationVariable("map") UUID mapId,
            @Valid @Payload TableCommand command) {
        var campaign = new CampaignId(campaignId);
        var map = new MapId(mapId);
        var who = me.id();
        var hand = new Hand(who, device);
        switch (command) {
            case PutTokenCommand it -> putToken.execute(campaign, map, who, newToken(campaign, it));
            case HideTokenCommand it ->
                hideToken.execute(campaign, map, who, new TokenId(it.token()), it.hidden(), it.version());
            case TurnTokenCommand it ->
                turnToken.execute(campaign, map, who, new TokenId(it.token()), it.rotation(), it.version());
            case RemoveTokenCommand it -> removeToken.execute(campaign, map, who, new TokenId(it.token()));
            case TakeTokenCommand it -> holdToken.take(campaign, map, hand, new TokenId(it.token()));
            case CarryTokenCommand it -> holdToken.carry(hand, new TokenId(it.token()), new Point(it.x(), it.y()));
            case LetGoTokenCommand it -> holdToken.letGo(hand, new TokenId(it.token()));
            case MoveTokenCommand it ->
                moveToken.execute(
                        campaign, map, hand, new TokenId(it.token()), new Point(it.x(), it.y()), it.version());
            case EditCreatureCommand it ->
                editCreature.look(
                        campaign,
                        map,
                        who,
                        new TokenId(it.token()),
                        CreatureView.look(it.name(), it.image(), it.emblem(), it.size(), it.owner()),
                        it.version());
            case WriteNumbersCommand it ->
                editCreature.numbers(
                        campaign,
                        map,
                        who,
                        new TokenId(it.token()),
                        Optional.ofNullable(it.maxHealth()),
                        new Stats(
                                Optional.ofNullable(it.armorClass()),
                                it.initiativeBonus(),
                                it.speed(),
                                Optional.ofNullable(it.darkvision()).orElse(0.0)),
                        it.version());
            case WriteNotesCommand it -> editCreature.notes(campaign, map, who, new TokenId(it.token()), it.notes());
            case ShowHealthCommand it ->
                editCreature.healthShown(campaign, map, who, new TokenId(it.token()), Optional.ofNullable(it.shown()));
            case DrawCommand it -> draw.execute(campaign, map, who, newDrawing(it));
            case EraseCommand it -> erase.execute(campaign, map, who, new DrawingId(it.drawing()));
            case EraseEverythingCommand it -> erase.everything(campaign, map, who);
            case PointCommand it -> pointAt.execute(campaign, map, who, new Point(it.x(), it.y()));
            case CarryLightCommand it ->
                carryLight.execute(campaign, map, who, new TokenId(it.token()), Optional.ofNullable(it.light()));
            case UncoverCommand it -> openPlaces.open(campaign, map, who, it.area(), player(it.only()));
            case CoverCommand it -> openPlaces.close(campaign, map, who, it.area(), player(it.only()));
            case BuildCommand it ->
                buildWalls.build(
                        campaign,
                        map,
                        who,
                        it.walls().stream().map(WallView::toNewWall).toList());
            case DemolishCommand it ->
                buildWalls.demolish(
                        campaign, map, who, it.walls().stream().map(WallId::new).collect(toSet()));
            case OpenDoorCommand it -> buildWalls.open(campaign, map, who, new WallId(it.door()), it.open());
        }
        return Done.DONE;
    }

    @Override
    public void gone(String device) {
        holdToken.letGoOfEverything(device);
    }

    private static Optional<AccountId> player(UUID only) {
        return Optional.ofNullable(only).map(AccountId::new);
    }

    private static NewToken newToken(CampaignId campaign, PutTokenCommand it) {
        return new NewToken(
                new TokenId(it.id()),
                it.creature().toCreature(campaign),
                new Point(it.x(), it.y()),
                it.rotation(),
                it.hidden());
    }

    private static NewDrawing newDrawing(DrawCommand it) {
        return new NewDrawing(
                new DrawingId(it.id()),
                it.kind(),
                DrawingView.toPoints(it.points()),
                Optional.ofNullable(it.words()).orElse(""),
                new Ink(it.colour(), it.thickness(), it.filled()),
                it.hidden());
    }
}
