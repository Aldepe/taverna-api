package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.images.ImagePieces;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;

/** A piece of the image of a map with fog, with only what this player has seen of it. The DM has the whole image. */
@UseCase
public class ReadPiece {

    private final Desk desk;
    private final ImagePieces pieces;

    ReadPiece(Desk desk, ImagePieces pieces) {
        this.desk = desk;
        this.pieces = pieces;
    }

    /** The print says which part of it is seen, so while it is the same the piece is the same too. */
    public record Piece(byte[] content, String print) {}

    public Piece execute(CampaignId campaign, MapId id, AccountId who, int column, int row) {
        var viewer = desk.member(campaign, who);
        var map = desk.open(campaign, id, viewer);
        var seen = map.fog()
                .map(fog -> fog.shownTo(who))
                .filter(area -> area.mesh().hasPiece(column, row) && area.touches(column, row))
                .orElseThrow(() -> new RefusedException(TabletopProblem.NOTHING_TO_SEE));
        return new Piece(pieces.piece(map.map().image(), column, row, seen), seen.printOf(column, row));
    }
}
