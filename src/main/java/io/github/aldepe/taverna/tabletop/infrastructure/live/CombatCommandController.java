package io.github.aldepe.taverna.tabletop.infrastructure.live;

import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.live.Done;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.tabletop.application.ChangeStates;
import io.github.aldepe.taverna.tabletop.application.PassTurn;
import io.github.aldepe.taverna.tabletop.application.RunCombat;
import io.github.aldepe.taverna.tabletop.application.Strike;
import io.github.aldepe.taverna.tabletop.application.Strike.Target;
import io.github.aldepe.taverna.tabletop.application.UsePower;
import io.github.aldepe.taverna.tabletop.application.WriteInitiative;
import io.github.aldepe.taverna.tabletop.domain.BlowId;
import io.github.aldepe.taverna.tabletop.domain.TokenId;
import io.github.aldepe.taverna.tabletop.infrastructure.live.CombatCommand.EndCombatCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.CombatCommand.JoinCombatCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.CombatCommand.LeaveCombatCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.CombatCommand.NextTurnCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.CombatCommand.PlayBeforeCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.CombatCommand.PreviousTurnCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.CombatCommand.PutStateCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.CombatCommand.RollInitiativeCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.CombatCommand.StrikeCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.CombatCommand.TakeStateAwayCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.CombatCommand.UndoBlowsCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.CombatCommand.UsePowerCommand;
import io.github.aldepe.taverna.tabletop.infrastructure.live.CombatCommand.WriteInitiativeCommand;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;

/** Takes each command to its use case, which is the one that decides whether this person can do it. */
@Controller
class CombatCommandController {

    private final RunCombat runCombat;
    private final WriteInitiative writeInitiative;
    private final PassTurn passTurn;
    private final Strike strike;
    private final ChangeStates changeStates;
    private final UsePower usePower;

    CombatCommandController(
            RunCombat runCombat,
            WriteInitiative writeInitiative,
            PassTurn passTurn,
            Strike strike,
            ChangeStates changeStates,
            UsePower usePower) {
        this.runCombat = runCombat;
        this.writeInitiative = writeInitiative;
        this.passTurn = passTurn;
        this.strike = strike;
        this.changeStates = changeStates;
        this.usePower = usePower;
    }

    @MessageMapping("/campaigns/{campaign}/maps/{map}/combat")
    Done handle(
            @AuthenticationPrincipal SignedInAccount me,
            @DestinationVariable("campaign") UUID campaignId,
            @DestinationVariable("map") UUID mapId,
            @Valid @Payload CombatCommand command) {
        var campaign = new CampaignId(campaignId);
        var map = new MapId(mapId);
        var who = me.id();
        switch (command) {
            case JoinCombatCommand(var tokens) ->
                runCombat.join(
                        campaign, map, who, tokens.stream().map(TokenId::new).toList());
            case LeaveCombatCommand(var token) -> runCombat.leave(campaign, map, who, new TokenId(token));
            case PlayBeforeCommand(var token, var other) ->
                runCombat.playBefore(campaign, map, who, new TokenId(token), new TokenId(other));
            case EndCombatCommand() -> runCombat.end(campaign, map, who);
            case WriteInitiativeCommand(var token, var value) ->
                writeInitiative.write(campaign, map, who, new TokenId(token), value);
            case RollInitiativeCommand(var token) -> writeInitiative.roll(campaign, map, who, new TokenId(token));
            case NextTurnCommand(var token, var round) ->
                passTurn.execute(campaign, map, who, Optional.ofNullable(token).map(TokenId::new), round);
            case PreviousTurnCommand(var token, var round) ->
                passTurn.goBack(campaign, map, who, Optional.ofNullable(token).map(TokenId::new), round);
            case StrikeCommand(var kind, var amount, var targets) ->
                strike.execute(campaign, map, who, kind, amount, targets(targets));
            case UndoBlowsCommand(var blows) ->
                strike.undo(campaign, map, who, blows.stream().map(BlowId::new).toList());
            case PutStateCommand(var token, var condition, var level, var rounds) ->
                changeStates.put(campaign, map, who, new TokenId(token), condition, level, Optional.ofNullable(rounds));
            case TakeStateAwayCommand(var token, var condition) ->
                changeStates.takeAway(campaign, map, who, new TokenId(token), condition);
            case UsePowerCommand(var token, var power, var used) ->
                usePower.execute(campaign, map, who, new TokenId(token), power, used);
        }
        return Done.DONE;
    }

    private static List<Target> targets(List<CombatCommand.TargetView> targets) {
        return targets.stream()
                .map(it -> new Target(new BlowId(it.blow()), new TokenId(it.token()), it.half()))
                .toList();
    }
}
