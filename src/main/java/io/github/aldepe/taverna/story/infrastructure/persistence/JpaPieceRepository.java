package io.github.aldepe.taverna.story.infrastructure.persistence;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.story.application.PieceRepositoryPort;
import io.github.aldepe.taverna.story.domain.Piece;
import io.github.aldepe.taverna.story.domain.PieceId;
import io.github.aldepe.taverna.story.domain.PieceKind;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Repository;

@Repository
class JpaPieceRepository implements PieceRepositoryPort {

    private final PieceJpaRepository pieces;
    private final EntityManager entities;

    JpaPieceRepository(PieceJpaRepository pieces, EntityManager entities) {
        this.pieces = pieces;
        this.entities = entities;
    }

    @Override
    public Optional<Piece> find(PieceId id) {
        return pieces.findById(id.value()).map(PieceEntity::toPiece);
    }

    @Override
    public List<Piece> of(PageId page) {
        return toPieces(pieces.findByPageIdOrderByPlaceAscIdAsc(page.value()));
    }

    @Override
    public List<Piece> in(CampaignId campaign, Set<PieceKind> kinds) {
        return toPieces(pieces.findIn(campaign.value(), kinds));
    }

    @Override
    public List<Piece> pointingAt(CampaignId campaign, PageId page) {
        return toPieces(pieces.findPointingAt(campaign.value(), page.value(), page.toString()));
    }

    @Override
    public List<Piece> pointing(CampaignId campaign) {
        return toPieces(pieces.findPointing(campaign.value()));
    }

    @Override
    public void add(Piece piece) {
        entities.persist(new PieceEntity(piece));
    }

    @Override
    public void save(Piece piece) {
        pieces.findById(piece.id().value()).orElseThrow().edit(piece);
    }

    @Override
    public void delete(PieceId id) {
        pieces.deleteDirectly(id.value());
    }

    private static List<Piece> toPieces(List<PieceEntity> rows) {
        return rows.stream().map(PieceEntity::toPiece).toList();
    }
}
