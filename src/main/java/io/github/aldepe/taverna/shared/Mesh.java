package io.github.aldepe.taverna.shared;

/**
 * A fine net over an image, to say which parts of it somebody has seen. Each cell is a square of so many pixels. The
 * image also travels cut in bigger pieces, and there are always whole cells in each one.
 */
public record Mesh(int width, int height, int cell) {

    /** How many pixels a piece has on each side. The last ones can be smaller. */
    public static final int PIECE = 512;

    private static final int SMALLEST_CELL = 4;
    private static final int MOST_CELLS = 512;

    public Mesh {
        if (width < 1
                || height < 1
                || cell < 1
                || PIECE % cell != 0
                || Math.max(howMany(width, cell), howMany(height, cell)) > MOST_CELLS) {
            throw new IllegalArgumentException("There is no such mesh");
        }
    }

    /** The same image always has the same one. No image is so big that it needs cells larger than a piece. */
    public static Mesh over(int width, int height) {
        var cell = SMALLEST_CELL;
        while (cell < PIECE && Math.max(width, height) > cell * MOST_CELLS) {
            cell *= 2;
        }
        return new Mesh(width, height, cell);
    }

    public int columns() {
        return howMany(width, cell);
    }

    public int rows() {
        return howMany(height, cell);
    }

    public int size() {
        return columns() * rows();
    }

    public int pieceColumns() {
        return howMany(width, PIECE);
    }

    public int pieceRows() {
        return howMany(height, PIECE);
    }

    public boolean hasPiece(int column, int row) {
        return column >= 0 && row >= 0 && column < pieceColumns() && row < pieceRows();
    }

    private static int howMany(int length, int each) {
        return Math.ceilDiv(length, each);
    }
}
