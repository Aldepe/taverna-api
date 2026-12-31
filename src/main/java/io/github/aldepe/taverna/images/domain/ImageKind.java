package io.github.aldepe.taverna.images.domain;

/** What an image is for, which says how big it can be. */
public enum ImageKind {
    MAP(8192, 20),
    TOKEN(1024, 2),
    /** Something to look at, such as a landscape, a letter or the door of a tomb. */
    PICTURE(4096, 10);

    private static final int MEGABYTE = 1024 * 1024;

    private final int maxSide;
    private final int maxBytes;

    ImageKind(int maxSide, int maxMegabytes) {
        this.maxSide = maxSide;
        this.maxBytes = maxMegabytes * MEGABYTE;
    }

    /** To show many of them in a list. */
    public boolean hasSmallOne() {
        return this != TOKEN;
    }

    boolean accepts(ImageFile file) {
        return file.width() <= maxSide && file.height() <= maxSide && file.bytes() <= maxBytes;
    }
}
