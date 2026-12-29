package io.github.aldepe.taverna.images.domain;

public enum ImageFormat {
    WEBP("image/webp"),
    JPEG("image/jpeg"),
    PNG("image/png");

    private final String mediaType;

    ImageFormat(String mediaType) {
        this.mediaType = mediaType;
    }

    public String mediaType() {
        return mediaType;
    }
}
