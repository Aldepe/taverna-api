package io.github.aldepe.taverna.tabletop.infrastructure.view;

/** How a part of a map travels. */
public final class AreaView {

    public static final String IN_WORDS =
            "Some of the cells of the mesh, row after row: how many are out, how many are in, how many are out again..."
                    + " Each number goes in groups of 7 bits, the lowest ones first, with the highest bit of the byte"
                    + " on while there are more, and all of it in base 64";

    /** More than anybody could ever paint, with an end for who only wants to be a nuisance. */
    public static final int LONGEST = 60_000;

    private AreaView() {}
}
