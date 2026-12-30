package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.UseCase;

/** Takes a character out of the campaign for good, with its tokens on every map. */
@UseCase
public class DeleteCharacter {

    private final Desk desk;
    private final Pieces pieces;
    private final CreatureRepositoryPort creatures;

    DeleteCharacter(Desk desk, Pieces pieces, CreatureRepositoryPort creatures) {
        this.desk = desk;
        this.pieces = pieces;
        this.creatures = creatures;
    }

    public void execute(CampaignId campaign, AccountId who, CreatureId id) {
        var turn = desk.turnOfDm(campaign, who);
        creatures
                .find(id)
                .filter(it -> it.campaign().equals(campaign))
                .ifPresent(character -> pieces.delete(turn, character));
    }
}
