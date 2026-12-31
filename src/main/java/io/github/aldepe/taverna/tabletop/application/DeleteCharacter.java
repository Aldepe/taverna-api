package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.archive.Trash;
import io.github.aldepe.taverna.archive.Trash.Discard;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.Deletable;
import io.github.aldepe.taverna.shared.UseCase;

/** Takes a character out of the campaign, with its tokens on every map. */
@UseCase
public class DeleteCharacter {

    private final Desk desk;
    private final Pieces pieces;
    private final CreatureRepositoryPort creatures;
    private final Trash trash;

    DeleteCharacter(Desk desk, Pieces pieces, CreatureRepositoryPort creatures, Trash trash) {
        this.desk = desk;
        this.pieces = pieces;
        this.creatures = creatures;
        this.trash = trash;
    }

    public void execute(CampaignId campaign, AccountId who, CreatureId id) {
        var turn = desk.turnOfDm(campaign, who);
        creatures
                .find(id)
                .filter(it -> it.campaign().equals(campaign))
                .ifPresent(character -> trash.keeping(
                        Discard.of(
                                campaign,
                                who,
                                Deletable.CHARACTER,
                                id.value(),
                                character.look().name()),
                        () -> pieces.delete(turn, character)));
    }
}
