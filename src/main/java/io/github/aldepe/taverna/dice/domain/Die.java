package io.github.aldepe.taverna.dice.domain;

/** One that has already stopped. It can be one that does not count, or one that is taken away. */
public record Die(int sides, int value, boolean kept, boolean minus) {

    int worth() {
        if (!kept) {
            return 0;
        }
        return minus ? -value : value;
    }
}
