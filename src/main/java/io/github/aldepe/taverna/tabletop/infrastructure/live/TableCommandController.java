package io.github.aldepe.taverna.tabletop.infrastructure.live;

import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.live.DeviceGone;
import io.github.aldepe.taverna.live.Done;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.tabletop.application.Draw;
import io.github.aldepe.taverna.tabletop.application.Draw.NewDrawing;
import io.github.aldepe.taverna.tabletop.application.EditToken;
import io.github.aldepe.taverna.tabletop.application.EditToken.Changes;
import io.github.aldepe.taverna.tabletop.application.Erase;
import io.github.aldepe.taverna.tabletop.application.HandsPort.Hand;
import io.github.aldepe.taverna.tabletop.application.HoldToken;
import io.github.aldepe.taverna.tabletop.application.MoveToken;
import io.github.aldepe.taverna.tabletop.application.PointAt;
import io.github.aldepe.taverna.tabletop.application.PutToken;
import io.github.aldepe.taverna.tabletop.application.PutToken.NewToken;
import io.github.aldepe.taverna.tabletop.application.RemoveToken;
import io.github.aldepe.taverna.tabletop.application.TurnToken;
import io.github.aldepe.taverna.tabletop.domain.DrawingId;
import io.github.aldepe.taverna.tabletop.domain.Ink;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.Point;
import io.github.aldepe.taverna.tabletop.domain.TokenId;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.CarryTokenCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.DrawCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.EditTokenCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.EraseCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.EraseEverythingCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.LetGoTokenCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.MoveTokenCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.PointCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.PutTokenCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.RemoveTokenCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.TakeTokenCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.TableCommand.TurnTokenCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.view.DrawingView;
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
    private final EditToken editToken;
    private final TurnToken turnToken;
    private final RemoveToken removeToken;
    private final HoldToken holdToken;
    private final MoveToken moveToken;
    private final Draw draw;
    private final Erase erase;
    private final PointAt pointAt;

    TableCommandController(
            PutToken putToken,
            EditToken editToken,
            TurnToken turnToken,
            RemoveToken removeToken,
            HoldToken holdToken,
            MoveToken moveToken,
            Draw draw,
            Erase erase,
            PointAt pointAt) {
        this.putToken = putToken;
        this.editToken = editToken;
        this.turnToken = turnToken;
        this.removeToken = removeToken;
        this.holdToken = holdToken;
        this.moveToken = moveToken;
        this.draw = draw;
        this.erase = erase;
        this.pointAt = pointAt;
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
            case PutTokenCommand it -> putToken.execute(campaign, map, who, newToken(it));
            case EditTokenCommand it -> editToken.execute(campaign, map, who, changes(it));
            case TurnTokenCommand it ->
                turnToken.execute(campaign, map, who, new TokenId(it.token()), it.rotation(), it.version());
            case RemoveTokenCommand it -> removeToken.execute(campaign, map, who, new TokenId(it.token()));
            case TakeTokenCommand it -> holdToken.take(campaign, map, hand, new TokenId(it.token()));
            case CarryTokenCommand it -> holdToken.carry(hand, new TokenId(it.token()), new Point(it.x(), it.y()));
            case LetGoTokenCommand it -> holdToken.letGo(hand, new TokenId(it.token()));
            case MoveTokenCommand it ->
                moveToken.execute(
                        campaign, map, hand, new TokenId(it.token()), new Point(it.x(), it.y()), it.version());
            case DrawCommand it -> draw.execute(campaign, map, who, newDrawing(it));
            case EraseCommand it -> erase.execute(campaign, map, who, new DrawingId(it.drawing()));
            case EraseEverythingCommand it -> erase.everything(campaign, map, who);
            case PointCommand it -> pointAt.execute(campaign, map, who, new Point(it.x(), it.y()));
        }
        return Done.DONE;
    }

    @Override
    public void gone(String device) {
        holdToken.letGoOfEverything(device);
    }

    private static NewToken newToken(PutTokenCommand it) {
        return new NewToken(
                new TokenId(it.id()),
                it.name(),
                Optional.ofNullable(it.image()).map(ImageId::new),
                new Point(it.x(), it.y()),
                it.size(),
                it.rotation(),
                Optional.ofNullable(it.owner()).map(AccountId::new),
                it.hidden());
    }

    private static Changes changes(EditTokenCommand it) {
        return new Changes(
                new TokenId(it.token()),
                it.name(),
                Optional.ofNullable(it.image()).map(ImageId::new),
                it.size(),
                Optional.ofNullable(it.owner()).map(AccountId::new),
                it.hidden(),
                it.version());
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
