package io.github.aldepe.taverna.archive.infrastructure;

import io.github.aldepe.taverna.archive.application.OpenTrash;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Throws away what has been in the trash for too long. */
@Component
class Caretaker implements ApplicationRunner, DisposableBean {

    private static final Logger LOG = LoggerFactory.getLogger(Caretaker.class);

    private final OpenTrash openTrash;
    private final ScheduledExecutorService aside = new ScheduledThreadPoolExecutor(
            1, Thread.ofPlatform().name("caretaker").daemon().factory());

    Caretaker(OpenTrash openTrash) {
        this.openTrash = openTrash;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        aside.scheduleWithFixedDelay(this::tidy, 1, TimeUnit.HOURS.toMinutes(1), TimeUnit.MINUTES);
    }

    private void tidy() {
        try {
            openTrash.forgetTheOldOnes();
        } catch (RuntimeException error) {
            LOG.error("What nobody wants any more could not be thrown away", error);
        }
    }

    @Override
    public void destroy() {
        aside.shutdownNow();
    }
}
