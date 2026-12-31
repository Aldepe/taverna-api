package io.github.aldepe.taverna.images.application;

/** Paints over a part of a piece of an image. */
public interface StencilPort {

    /** Which cells are covered, each one with so many pixels on each side. They are counted from the corner of the piece. */
    @FunctionalInterface
    interface Covered {
        boolean at(int column, int row);
    }

    byte[] paintOver(byte[] piece, int cell, Covered covered);
}
