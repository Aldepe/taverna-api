package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.Creature;
import io.github.aldepe.taverna.tabletop.domain.Point;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import io.github.aldepe.taverna.tabletop.domain.Token;
import java.util.Optional;

/**
 * Puts a creature on a map. If it was already in the campaign, only its identifier counts: it comes as it is. The web
 * chooses the identifiers, so sending it twice, because the first answer got lost, puts only one.
 */
@UseCase
public class PutToken {

    static final int MAX_TOKENS = 500;
    static final int MAX_CREATURES = 5000;

    private final Desk desk;
    private final Looks looks;
    private final Pieces pieces;
    private final TokenRepositoryPort tokens;
    private final CreatureRepositoryPort creatures;

    PutToken(Desk desk, Looks looks, Pieces pieces, TokenRepositoryPort tokens, CreatureRepositoryPort creatures) {
        this.desk = desk;
        this.looks = looks;
        this.pieces = pieces;
        this.tokens = tokens;
        this.creatures = creatures;
    }

    public record NewToken(TokenId id, Creature creature, Point at, int rotation, boolean hidden) {}

    public void execute(CampaignId campaign, MapId id, AccountId who, NewToken what) {
        var turn = desk.turnOfDm(campaign, who);
        var map = turn.open(id);
        var same = tokens.find(what.id());
        if (same.isPresent()) {
            if (!same.get().map().equals(id)) {
                throw new RefusedException(TabletopProblem.TOKEN_NOT_VALID);
            }
            return;
        }
        if (tokens.count(id) >= MAX_TOKENS) {
            throw new RefusedException(TabletopProblem.TOO_MANY_THINGS);
        }
        var known = creatures.find(what.creature().id());
        var creature = known.orElseGet(() -> add(what.creature()));
        if (!creature.campaign().equals(campaign)) {
            throw new RefusedException(TabletopProblem.TOKEN_NOT_VALID);
        }
        if (tokens.of(creature.id()).stream().anyMatch(token -> token.map().equals(id))) {
            throw new RefusedException(TabletopProblem.CREATURE_ALREADY_HERE);
        }
        pieces.put(
                turn,
                map,
                new Token(what.id(), id, creature, map.map().inside(what.at()), what.rotation(), what.hidden(), 0));
        if (known.isEmpty()) {
            pieces.tellCharacter(turn, Optional.empty(), Optional.of(creature));
        }
    }

    private Creature add(Creature creature) {
        if (creatures.count(creature.campaign()) >= MAX_CREATURES) {
            throw new RefusedException(TabletopProblem.TOO_MANY_THINGS);
        }
        looks.check(creature.campaign(), creature.look());
        creatures.add(creature);
        return creature;
    }
}
