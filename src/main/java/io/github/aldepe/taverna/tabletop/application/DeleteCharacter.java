package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.CreatureId;

/** Takes a character out of the campaign for good, with its tokens on every map. */
@UseCase
public class DeleteCharacter {

    private final Desk desk;
    private final Pieces pieces;
    private final CreatureRepositoryPort creatures;
    private final TokenRepositoryPort tokens;

    DeleteCharacter(Desk desk, Pieces pieces, CreatureRepositoryPort creatures, TokenRepositoryPort tokens) {
        this.desk = desk;
        this.pieces = pieces;
        this.creatures = creatures;
        this.tokens = tokens;
    }

    public void execute(CampaignId campaign, AccountId who, CreatureId id) {
        var turn = desk.turnOfDm(campaign, who);
        if (creatures.find(id).filter(it -> it.campaign().equals(campaign)).isPresent()) {
            tokens.of(id).forEach(token -> pieces.takeAway(turn, token));
            creatures.delete(id);
        }
    }
}
