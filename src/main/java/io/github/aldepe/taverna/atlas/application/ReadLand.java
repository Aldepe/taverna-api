package io.github.aldepe.taverna.atlas.application;

import io.github.aldepe.taverna.atlas.domain.AtlasProblem;
import io.github.aldepe.taverna.atlas.domain.Explored;
import io.github.aldepe.taverna.atlas.domain.WorldMapId;
import io.github.aldepe.taverna.images.ImagePieces;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;

/** A piece of the image of a map with fog, with only what is known of it. The DM has the whole image. */
@UseCase
public class ReadLand {

    private final Cartographer cartographer;
    private final ImagePieces pieces;

    ReadLand(Cartographer cartographer, ImagePieces pieces) {
        this.cartographer = cartographer;
        this.pieces = pieces;
    }

    /** The print says which part of it is known, so while it is the same the piece is the same too. */
    public record Land(byte[] content, String print) {}

    public Land execute(CampaignId campaign, WorldMapId id, AccountId who, int column, int row) {
        var viewer = cartographer.member(campaign, who);
        var map = cartographer.map(campaign, id);
        if (!viewer.dm() && !map.shown()) {
            throw new RefusedException(AtlasProblem.WORLD_MAP_NOT_FOUND);
        }
        var known = map.explored()
                .map(Explored::area)
                .filter(area -> area.mesh().hasPiece(column, row) && area.touches(column, row))
                .orElseThrow(() -> new RefusedException(AtlasProblem.LAND_NOT_KNOWN));
        return new Land(pieces.piece(map.image(), column, row, known), known.printOf(column, row));
    }
}
