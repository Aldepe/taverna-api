package io.github.aldepe.taverna.images.domain;

import io.github.aldepe.taverna.shared.Reason;

public enum ImageProblem implements Reason {
    IMAGE_NOT_FOUND(Kind.NOT_FOUND, "There is no such image, or it is not for whoever is asking."),
    NOT_AN_IMAGE(Kind.NOT_ACCEPTABLE, "The file is not a whole WebP, JPEG or PNG image."),
    IMAGE_TOO_BIG(Kind.NOT_ACCEPTABLE, "The image has too many pixels or is too heavy."),
    IMAGE_NAME_NOT_VALID(Kind.NOT_ACCEPTABLE, "The name of the image needs between 1 and 80 characters."),
    PIECES_NOT_VALID(Kind.NOT_ACCEPTABLE, "The pieces are not the ones of this image, or they are not JPEG."),
    TOO_MANY_IMAGES(Kind.CONFLICT, "The campaign cannot have more images. Some have to be deleted first.");

    private final Kind kind;
    private final String explanation;

    ImageProblem(Kind kind, String explanation) {
        this.kind = kind;
        this.explanation = explanation;
    }

    @Override
    public Kind kind() {
        return kind;
    }

    @Override
    public String explanation() {
        return explanation;
    }
}
