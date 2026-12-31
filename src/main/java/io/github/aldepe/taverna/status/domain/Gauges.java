package io.github.aldepe.taverna.status.domain;

/**
 * What the PC says about itself now. The sizes are in bytes.
 *
 * @param messages all that have been sent since it was started
 * @param mostMemory the memory that it can use
 * @param freeDisk what is left in the disk of the images
 * @param database what the database took to answer, in milliseconds
 */
public record Gauges(
        Speed speed,
        long messages,
        double processor,
        long memory,
        long mostMemory,
        long freeDisk,
        long wholeDisk,
        double database,
        long databaseSize) {

    /** Below this, an evening with new maps could fill it. */
    private static final long LITTLE_DISK = 3L * 1024 * 1024 * 1024;

    public boolean isRunningOutOfDisk() {
        return freeDisk < LITTLE_DISK;
    }
}
