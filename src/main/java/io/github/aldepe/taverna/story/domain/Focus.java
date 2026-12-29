package io.github.aldepe.taverna.story.domain;

/** The point of a picture that has to stay in sight when it does not fit, in hundredths from its top left corner. */
public record Focus(int x, int y) {

    public static final Focus MIDDLE = new Focus(50, 50);

    private static final int END = 100;

    public Focus {
        x = Math.clamp(x, 0, END);
        y = Math.clamp(y, 0, END);
    }
}
