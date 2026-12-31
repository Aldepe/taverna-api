package io.github.aldepe.taverna.status.infrastructure.gauges;

import io.github.aldepe.taverna.platform.Stopwatch;
import io.github.aldepe.taverna.status.application.GaugesPort;
import io.github.aldepe.taverna.status.domain.Gauges;
import io.github.aldepe.taverna.status.domain.Speed;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Most of it is already measured by Micrometer. The rest is only asking Java and the database. */
@Component
final class MicrometerGauges implements GaugesPort {

    private static final int OF_A_HUNDRED = 100;
    private static final double NANOS_OF_A_MILLISECOND = TimeUnit.MILLISECONDS.toNanos(1);

    private final MeterRegistry meters;
    private final JdbcClient database;
    private final FileStore disk;

    MicrometerGauges(MeterRegistry meters, JdbcClient database, @Value("${taverna.images-dir}") Path images)
            throws IOException {
        this.meters = meters;
        this.database = database;
        this.disk = Files.getFileStore(Files.createDirectories(images));
    }

    @Override
    public Gauges read() {
        var java = Runtime.getRuntime();
        var asked = System.nanoTime();
        var databaseSize = database.sql("select pg_database_size(current_database())")
                .query(Long.class)
                .single();
        var answered = System.nanoTime();
        try {
            return new Gauges(
                    speed(),
                    (long) Optional.ofNullable(meters.find(Stopwatch.MESSAGES).counter())
                            .map(Counter::count)
                            .orElse(0.0)
                            .doubleValue(),
                    processor(),
                    java.totalMemory() - java.freeMemory(),
                    java.maxMemory(),
                    disk.getUsableSpace(),
                    disk.getTotalSpace(),
                    (answered - asked) / NANOS_OF_A_MILLISECOND,
                    databaseSize);
        } catch (IOException error) {
            throw new UncheckedIOException("The disk does not say how much is left", error);
        }
    }

    /** The first time it is asked, it may not know it yet. */
    private double processor() {
        return Optional.ofNullable(meters.find("process.cpu.usage").gauge())
                .map(Gauge::value)
                .filter(value -> value >= 0)
                .map(value -> value * OF_A_HUNDRED)
                .orElse(0.0);
    }

    private Speed speed() {
        var answers = meters.find(Stopwatch.ANSWERS).timer();
        return answers == null ? Speed.NOBODY_ASKED : speedOf(answers);
    }

    private static Speed speedOf(Timer answers) {
        var now = answers.takeSnapshot();
        var values = Arrays.stream(now.percentileValues())
                .mapToDouble(it -> it.value(TimeUnit.MILLISECONDS))
                .toArray();
        // Each one is an estimate, and two of them that are nearly the same can come out the other way round.
        var most = Math.max(values[0], values[1]);
        return new Speed((int) now.count(), values[0], most, Math.max(most, values[2]));
    }
}
