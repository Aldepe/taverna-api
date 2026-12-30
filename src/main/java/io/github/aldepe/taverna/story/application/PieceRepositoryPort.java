package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.story.domain.Piece;
import io.github.aldepe.taverna.story.domain.PieceId;
import io.github.aldepe.taverna.story.domain.PieceKind;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface PieceRepositoryPort {

    Optional<Piece> find(PieceId id);

    /** In their order. */
    List<Piece> of(PageId page);

    List<Piece> in(CampaignId campaign, Set<PieceKind> kinds);

    /** The links that lead to a page and the texts that mention it. */
    List<Piece> pointingAt(CampaignId campaign, PageId page);

    /** All the links, and all the texts that mention some page. */
    List<Piece> pointing(CampaignId campaign);

    void add(Piece piece);

    void save(Piece piece);

    void delete(PieceId id);
}
