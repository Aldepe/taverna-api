package io.github.aldepe.taverna.images.infrastructure.files;

import io.github.aldepe.taverna.images.application.ImageFilesPort.Version;
import io.github.aldepe.taverna.images.domain.Shelf;
import io.github.aldepe.taverna.images.domain.Shelf.OfAccount;
import io.github.aldepe.taverna.images.domain.Shelf.OfCampaign;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.Mesh;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Where each file is: a folder for each campaign, and one for each person who has some images of their own. The names are
 * identifiers, so nothing that somebody writes ends up in a path.
 */
record ImageFolder(Path root) {

    /** The image itself. */
    static final String WHOLE = "";

    static final String SMALL = "small";

    private static final Pattern PART = Pattern.compile("|small|\\d{1,3}-\\d{1,3}");

    static String partOf(Version version) {
        return version == Version.SMALL ? SMALL : WHOLE;
    }

    static String piece(int column, int row) {
        return column + "-" + row;
    }

    static List<String> pieces(int width, int height) {
        var mesh = Mesh.over(width, height);
        var pieces = new ArrayList<String>();
        for (var row = 0; row < mesh.pieceRows(); row++) {
            for (var column = 0; column < mesh.pieceColumns(); column++) {
                pieces.add(piece(column, row));
            }
        }
        return pieces;
    }

    Path of(Shelf shelf) {
        return root.resolve(
                switch (shelf) {
                    case OfCampaign(var campaign) -> campaign.toString();
                    case OfAccount(var account) -> "of-" + account;
                });
    }

    Path file(Shelf shelf, ImageId image, String part) {
        if (!PART.matcher(part).matches()) {
            throw new IllegalArgumentException("An image has no such part: " + part);
        }
        return of(shelf).resolve(image + (part.isEmpty() ? "" : "-" + part));
    }
}
