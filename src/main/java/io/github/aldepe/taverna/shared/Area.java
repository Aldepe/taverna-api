package io.github.aldepe.taverna.shared;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.Base64;
import java.util.BitSet;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;

/** Some of the cells of a mesh. It never changes: with something more or something less, it is another one. */
public final class Area {

    private static final int BITS_OF_A_BYTE = 8;
    private static final int LOW_BITS = 0x7F;
    private static final int MORE_COMES = 0x80;
    private static final int FNV_START = 0x811C9DC5;
    private static final int FNV_PRIME = 0x01000193;

    private final Mesh mesh;
    private final BitSet cells;

    private Area(Mesh mesh, BitSet cells) {
        this.mesh = Objects.requireNonNull(mesh, "mesh");
        this.cells = cells;
    }

    public static Area none(Mesh mesh) {
        return new Area(mesh, new BitSet());
    }

    public static Area all(Mesh mesh) {
        var cells = new BitSet(mesh.size());
        cells.set(0, mesh.size());
        return new Area(mesh, cells);
    }

    /** As it was saved. */
    public static Area of(Mesh mesh, byte[] saved) {
        return new Area(mesh, BitSet.valueOf(saved));
    }

    /** One bit for each cell, row after row. */
    public byte[] toBytes() {
        return cells.toByteArray();
    }

    /** To fill it row by row. What falls outside does not count. */
    public static final class Painter {

        private final Mesh mesh;
        private final BitSet cells;

        public Painter(Mesh mesh) {
            this.mesh = mesh;
            this.cells = new BitSet(mesh.size());
        }

        /** The cells of a row whose centre is between two places, in pixels. */
        public void fill(int row, double from, double to) {
            var first = Math.max(0, (int) Math.ceil(from / mesh.cell() - 0.5));
            var last = Math.min(mesh.columns() - 1, (int) Math.floor(to / mesh.cell() - 0.5));
            if (first <= last) {
                var start = row * mesh.columns();
                cells.set(start + first, start + last + 1);
            }
        }

        public Area done() {
            return new Area(mesh, (BitSet) cells.clone());
        }
    }

    public Mesh mesh() {
        return mesh;
    }

    public boolean isEmpty() {
        return cells.isEmpty();
    }

    /** Whether the cell of this place, in pixels, is one of them. */
    public boolean has(double x, double y) {
        var column = Math.clamp((long) Math.floor(x / mesh.cell()), 0, mesh.columns() - 1);
        var row = Math.clamp((long) Math.floor(y / mesh.cell()), 0, mesh.rows() - 1);
        return hasCell(column, row);
    }

    public boolean hasCell(int column, int row) {
        return cells.get(row * mesh.columns() + column);
    }

    public Area with(Area more) {
        return combined(more, BitSet::or);
    }

    public Area without(Area less) {
        return combined(less, BitSet::andNot);
    }

    private Area combined(Area other, BiConsumer<BitSet, BitSet> how) {
        if (!mesh.equals(other.mesh)) {
            throw new IllegalArgumentException("They are parts of different images");
        }
        var both = (BitSet) cells.clone();
        how.accept(both, other.cells);
        return new Area(mesh, both);
    }

    /** Whether a piece of the image is all inside. */
    public boolean fills(int pieceColumn, int pieceRow) {
        return rowsOf(pieceRow).allMatch(row -> {
            var start = row * mesh.columns();
            return cells.nextClearBit(start + firstColumnOf(pieceColumn)) >= start + lastColumnOf(pieceColumn);
        });
    }

    /** Whether there is something of it in a piece of the image. */
    public boolean touches(int pieceColumn, int pieceRow) {
        return rowsOf(pieceRow).anyMatch(row -> {
            var start = row * mesh.columns();
            var next = cells.nextSetBit(start + firstColumnOf(pieceColumn));
            return next >= 0 && next < start + lastColumnOf(pieceColumn);
        });
    }

    /**
     * Something short that is different when what is seen of a piece is different, so that a browser can keep each one.
     * The web does the same sum.
     */
    public String printOf(int pieceColumn, int pieceRow) {
        var print = FNV_START;
        for (var row : rowsOf(pieceRow).toArray()) {
            for (var first = firstColumnOf(pieceColumn); first < lastColumnOf(pieceColumn); first += BITS_OF_A_BYTE) {
                print = (print ^ eightCells(row, first, lastColumnOf(pieceColumn))) * FNV_PRIME;
            }
        }
        return Integer.toHexString(print);
    }

    private int eightCells(int row, int first, int end) {
        return IntStream.range(first, Math.min(end, first + BITS_OF_A_BYTE))
                .filter(column -> hasCell(column, row))
                .map(column -> 1 << column - first)
                .sum();
    }

    private IntStream rowsOf(int pieceRow) {
        var each = Mesh.PIECE / mesh.cell();
        var first = Math.multiplyExact(pieceRow, each);
        return IntStream.range(first, Math.min(mesh.rows(), Math.addExact(first, each)));
    }

    private int firstColumnOf(int pieceColumn) {
        return Math.multiplyExact(pieceColumn, Mesh.PIECE / mesh.cell());
    }

    private int lastColumnOf(int pieceColumn) {
        return Math.min(mesh.columns(), Math.addExact(firstColumnOf(pieceColumn), Mesh.PIECE / mesh.cell()));
    }

    /**
     * To travel. It says how many cells in a row are out, how many are in, how many are out again... Each number goes in
     * as few bytes as it needs, and most of the areas fit in a line.
     */
    public String toText() {
        var runs = new ByteArrayOutputStream();
        var in = false;
        for (var at = 0; at < mesh.size(); in = !in) {
            var end = in ? cells.nextClearBit(at) : cells.nextSetBit(at);
            end = end < 0 ? mesh.size() : Math.min(end, mesh.size());
            write(runs, end - at);
            at = end;
        }
        return Base64.getEncoder().encodeToString(runs.toByteArray());
    }

    private static void write(ByteArrayOutputStream runs, int length) {
        var left = length;
        while (left > LOW_BITS) {
            runs.write(left & LOW_BITS | MORE_COMES);
            left >>>= 7;
        }
        runs.write(left);
    }

    /** The other way round. It refuses whatever is not exactly an area of this mesh. */
    public static Area read(Mesh mesh, String text, Reason otherwise) {
        try {
            var cells = new BitSet(mesh.size());
            var at = 0;
            var length = 0L;
            var shift = 0;
            var in = false;
            for (var each : Base64.getDecoder().decode(text)) {
                length |= (long) (each & LOW_BITS) << shift;
                shift += 7;
                if (length > mesh.size() - at) {
                    throw new RefusedException(otherwise);
                }
                if ((each & MORE_COMES) == 0) {
                    var end = at + (int) length;
                    if (in) {
                        cells.set(at, end);
                    }
                    at = end;
                    in = !in;
                    length = 0;
                    shift = 0;
                }
            }
            if (at != mesh.size() || shift != 0) {
                throw new RefusedException(otherwise);
            }
            return new Area(mesh, cells);
        } catch (IllegalArgumentException notEvenText) {
            throw new RefusedException(otherwise);
        }
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Area area && mesh.equals(area.mesh) && cells.equals(area.cells);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(new int[] {mesh.hashCode(), cells.hashCode()});
    }

    @Override
    public String toString() {
        return cells.cardinality() + " of " + mesh.size() + " cells";
    }
}
