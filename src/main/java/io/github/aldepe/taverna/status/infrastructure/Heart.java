package io.github.aldepe.taverna.status.infrastructure;

import io.github.aldepe.taverna.status.application.GiveNotice;
import io.github.aldepe.taverna.status.application.KeepBeating;
import io.github.aldepe.taverna.status.application.OutsidePort;
import io.github.aldepe.taverna.status.application.ReadTroubles;
import io.github.aldepe.taverna.status.application.TakePulse;
import io.github.aldepe.taverna.status.domain.Pulse;
import java.util.Optional;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** What the server does by itself to know how it is. It comes after the start has been written down. */
@Component
@Order
class Heart implements ApplicationRunner, DisposableBean {

    private static final Logger LOG = LoggerFactory.getLogger(Heart.class);
    private static final int MINUTES_BETWEEN_LOOKS_FROM_OUTSIDE = 10;
    private static final int MINUTES_BETWEEN_NOTICES = 15;

    private final KeepBeating keepBeating;
    private final TakePulse takePulse;
    private final Optional<OutsidePort> outside;
    private final ReadTroubles troubles;
    private final Optional<GiveNotice> notice;
    private final ScheduledExecutorService aside = new ScheduledThreadPoolExecutor(
            2, Thread.ofPlatform().name("heart-", 0).daemon().factory());

    Heart(
            KeepBeating keepBeating,
            TakePulse takePulse,
            Optional<OutsidePort> outside,
            ReadTroubles troubles,
            Optional<GiveNotice> notice) {
        this.keepBeating = keepBeating;
        this.takePulse = takePulse;
        this.outside = outside;
        this.troubles = troubles;
        this.notice = notice;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        every(1, "say that it is still here", keepBeating::stillHere);
        every((int) Pulse.EVERY.toMinutes(), "take its pulse", takePulse::execute);
        notice.ifPresent(it ->
                every(MINUTES_BETWEEN_NOTICES, "say what has to be looked at", () -> it.about(troubles.execute())));
        outside.ifPresent(door -> {
            aside.execute(() -> tryTo("see itself from outside", door::tryIt));
            every(MINUTES_BETWEEN_LOOKS_FROM_OUTSIDE, "see itself from outside", door::tryIt);
        });
    }

    private void every(int minutes, String what, Runnable action) {
        aside.scheduleAtFixedRate(() -> tryTo(what, action), minutes, minutes, TimeUnit.MINUTES);
    }

    /** If an error got out of here, there would never be another time. */
    private static void tryTo(String what, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException error) {
            LOG.warn("The server could not {}: {}", what, error.toString());
        }
    }

    @Override
    public void destroy() {
        aside.shutdownNow();
        tryTo("say goodbye", keepBeating::goodbye);
    }
}
