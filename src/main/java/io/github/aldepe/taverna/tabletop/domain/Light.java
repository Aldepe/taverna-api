package io.github.aldepe.taverna.tabletop.domain;

/** What somebody carries to see in the dark, with how far it reaches in metres, also where it is already dim. */
public enum Light {
    CANDLE(3),
    /** The spell reaches as far as one. */
    TORCH(12),
    LAMP(13.5),
    LANTERN(18);

    private final double metres;

    Light(double metres) {
        this.metres = metres;
    }

    public double metres() {
        return metres;
    }
}
