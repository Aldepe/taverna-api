package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.story.domain.Piece;
import io.github.aldepe.taverna.story.domain.PieceKind;
import java.util.List;
import java.util.Set;

/** All the secrets of a story together, for the DM to know which ones are still closed. */
@UseCase
public class ListSecrets {

    private final CampaignSeats seats;
    private final PieceRepositoryPort pieces;

    public ListSecrets(CampaignSeats seats, PieceRepositoryPort pieces) {
        this.seats = seats;
        this.pieces = pieces;
    }

    public List<Piece> execute(CampaignId campaign, AccountId who) {
        seats.asDm(campaign, who);
        return pieces.in(campaign, Set.of(PieceKind.SECRET));
    }
}
