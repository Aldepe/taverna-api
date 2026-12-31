package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.archive.Trash;
import io.github.aldepe.taverna.archive.Trash.Discard;
import io.github.aldepe.taverna.images.ImageLibrary;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Deletable;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.story.domain.Content;
import io.github.aldepe.taverna.story.domain.Page;
import io.github.aldepe.taverna.story.domain.Piece;
import io.github.aldepe.taverna.story.domain.PieceId;
import io.github.aldepe.taverna.story.domain.PieceKind;
import io.github.aldepe.taverna.story.domain.StoryProblem;
import java.util.ArrayList;
import java.util.Optional;
import java.util.function.UnaryOperator;

/** What the DM writes in a page, piece by piece. */
@UseCase
public class WritePieces {

    static final int MAX_PIECES = 100;

    private final Scribe scribe;
    private final PageRepositoryPort pages;
    private final PieceRepositoryPort pieces;
    private final ImageLibrary images;
    private final Trash trash;

    WritePieces(Scribe scribe, PageRepositoryPort pages, PieceRepositoryPort pieces, ImageLibrary images, Trash trash) {
        this.scribe = scribe;
        this.pages = pages;
        this.pieces = pieces;
        this.images = images;
        this.trash = trash;
    }

    public record NewPiece(PieceId id, PieceKind kind, Content content, Optional<PageId> link) {}

    /** The last one of the page. Sending it twice adds only one. */
    public void add(CampaignId campaign, AccountId who, PageId id, NewPiece what) {
        scribe.turnOfDm(campaign, who);
        var page = scribe.page(campaign, id);
        what.link().ifPresent(link -> scribe.page(campaign, link));
        if (what.link().filter(id::equals).isPresent()) {
            throw new RefusedException(StoryProblem.PIECE_NOT_VALID);
        }
        add(page, what, Optional.empty());
    }

    public void addPicture(
            CampaignId campaign,
            AccountId who,
            PageId id,
            PieceId piece,
            String caption,
            byte[] picture,
            byte[] small) {
        scribe.turnOfDm(campaign, who);
        var page = scribe.page(campaign, id);
        if (pieces.find(piece).isEmpty()) {
            var image = images.keepPicture(campaign, ChangePicture.nameOf(page), picture, small);
            var content = new Content(caption, "", Content.EMPTY.text());
            add(page, new NewPiece(piece, PieceKind.PICTURE, content, Optional.empty()), Optional.of(image));
        }
    }

    private void add(Page page, NewPiece what, Optional<ImageId> picture) {
        var same = pieces.find(what.id());
        if (same.isPresent()) {
            if (!same.get().page().equals(page.id())) {
                throw new RefusedException(StoryProblem.PIECE_NOT_VALID);
            }
            return;
        }
        var others = pieces.of(page.id());
        if (others.size() >= MAX_PIECES) {
            throw new RefusedException(StoryProblem.TOO_MANY_PIECES);
        }
        var readers = Curtain.fromTheBeginning(page, what.kind());
        var place = 1 + others.stream().mapToInt(Piece::place).max().orElse(-1);
        var piece = new Piece(
                what.id(), page.id(), what.kind(), what.content(), what.link(), picture, false, readers, place, 0);
        scribe.change(page, () -> pieces.add(piece));
    }

    /** The version is the one that was on the screen, so that nobody undoes what they have not seen. */
    public void write(CampaignId campaign, AccountId who, PageId id, PieceId which, Content content, int version) {
        change(campaign, who, id, which, piece -> {
            if (piece.version() != version) {
                throw new RefusedException(StoryProblem.PIECE_CHANGED);
            }
            return piece.written(content);
        });
    }

    public void tick(CampaignId campaign, AccountId who, PageId id, PieceId which, boolean done) {
        change(campaign, who, id, which, piece -> piece.done(done));
    }

    private void change(CampaignId campaign, AccountId who, PageId id, PieceId which, UnaryOperator<Piece> how) {
        scribe.turnOfDm(campaign, who);
        var page = scribe.page(campaign, id);
        var changed = how.apply(pieceOf(page, which));
        scribe.change(page, () -> pieces.save(changed));
    }

    /** It goes behind another one. Without it, or if it has just gone, it is the first one. */
    public void move(CampaignId campaign, AccountId who, PageId id, PieceId which, Optional<PieceId> behind) {
        scribe.turnOfDm(campaign, who);
        var page = scribe.page(campaign, id);
        var piece = pieceOf(page, which);
        var row = new ArrayList<>(pieces.of(id));
        row.removeIf(other -> other.id().equals(which));
        row.add(1 + behind.map(row.stream().map(Piece::id).toList()::indexOf).orElse(-1), piece);
        scribe.change(page, () -> {
            for (var i = 0; i < row.size(); i++) {
                pieces.save(row.get(i).at(i));
            }
        });
    }

    public void delete(CampaignId campaign, AccountId who, PageId id, PieceId which) {
        scribe.turnOfDm(campaign, who);
        var page = scribe.page(campaign, id);
        var piece = pieceOf(page, which);
        trash.keeping(
                Discard.of(
                        campaign,
                        who,
                        Deletable.PIECE,
                        which.value(),
                        piece.nameIn(page.cover().title())),
                () -> {
                    scribe.change(page, () -> pieces.delete(which));
                    piece.picture().ifPresent(images::delete);
                });
    }

    private Piece pieceOf(Page page, PieceId id) {
        return pieces.find(id)
                .filter(piece -> piece.page().equals(page.id()))
                .orElseThrow(() -> new RefusedException(StoryProblem.PIECE_NOT_FOUND));
    }
}
