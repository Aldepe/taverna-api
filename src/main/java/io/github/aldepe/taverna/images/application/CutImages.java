package io.github.aldepe.taverna.images.application;

import io.github.aldepe.taverna.images.ImagePieces;
import io.github.aldepe.taverna.images.domain.Image;
import io.github.aldepe.taverna.images.domain.ImageFile;
import io.github.aldepe.taverna.images.domain.ImageFormat;
import io.github.aldepe.taverna.images.domain.ImageProblem;
import io.github.aldepe.taverna.shared.Area;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.Mesh;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.List;
import java.util.stream.IntStream;

/** Keeps the pieces of an image next to it, and paints over what somebody has not seen before giving them one. */
@UseCase
public class CutImages implements ImagePieces {

    /** A piece is small, and nobody needs a heavier one. */
    private static final int MOST_BYTES = 1024 * 1024;

    private final ImageRepositoryPort images;
    private final ImageFilesPort files;
    private final StencilPort stencil;

    public CutImages(ImageRepositoryPort images, ImageFilesPort files, StencilPort stencil) {
        this.images = images;
        this.files = files;
        this.stencil = stencil;
    }

    @Override
    public boolean areThere(ImageId id) {
        return find(id).cut();
    }

    @Override
    public void keep(ImageId id, List<byte[]> pieces) {
        var image = find(id);
        if (image.cut()) {
            return;
        }
        var mesh = meshOf(image);
        if (pieces.size() != mesh.pieceColumns() * mesh.pieceRows()) {
            throw new RefusedException(ImageProblem.PIECES_NOT_VALID);
        }
        IntStream.range(0, pieces.size()).forEach(i -> {
            check(mesh, i % mesh.pieceColumns(), i / mesh.pieceColumns(), pieces.get(i));
            files.savePiece(image, i % mesh.pieceColumns(), i / mesh.pieceColumns(), pieces.get(i));
        });
        images.markAsCut(id);
    }

    /** It is a JPEG because every Java knows how to paint on one, and it is exactly the part that it has to be. */
    private static void check(Mesh mesh, int column, int row, byte[] piece) {
        var file = ImageFile.read(piece);
        if (file.format() != ImageFormat.JPEG
                || file.bytes() > MOST_BYTES
                || file.width() != Math.min(Mesh.PIECE, mesh.width() - column * Mesh.PIECE)
                || file.height() != Math.min(Mesh.PIECE, mesh.height() - row * Mesh.PIECE)) {
            throw new RefusedException(ImageProblem.PIECES_NOT_VALID);
        }
    }

    @Override
    public byte[] piece(ImageId id, int column, int row, Area seen) {
        var image = find(id);
        if (!image.cut() || !meshOf(image).hasPiece(column, row)) {
            throw new RefusedException(ImageProblem.IMAGE_NOT_FOUND);
        }
        var cell = seen.mesh().cell();
        var each = Mesh.PIECE / cell;
        var whole = files.readPiece(image, column, row);
        return seen.fills(column, row)
                ? whole
                : stencil.paintOver(whole, cell, (x, y) -> !seen.hasCell(column * each + x, row * each + y));
    }

    private static Mesh meshOf(Image image) {
        return Mesh.over(image.file().width(), image.file().height());
    }

    private Image find(ImageId id) {
        return images.find(id).orElseThrow(() -> new RefusedException(ImageProblem.IMAGE_NOT_FOUND));
    }
}
