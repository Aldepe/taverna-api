package io.github.aldepe.taverna.failures.infrastructure.log;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxy;
import ch.qos.logback.core.UnsynchronizedAppenderBase;
import io.github.aldepe.taverna.platform.FailureBook;
import java.util.Optional;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.slf4j.ILoggerFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * What fails when nobody is waiting for an answer, such as looking for what is new in the catalogue. It ends up in the log
 * as an error, wherever it comes from, so this one listens to the log.
 */
@Component
class ErrorsInTheLog extends UnsynchronizedAppenderBase<ILoggingEvent> implements ApplicationRunner {

    /** What comes from here has already been written down. */
    private static final String OURSELVES = ErrorsInTheLog.class.getPackageName();

    private static final int MOST_WAITING = 50;

    private final FailureBook failures;

    /** Aside, because whoever writes in the log may be in the middle of something. If there are too many, some get lost. */
    private final ExecutorService aside = new ThreadPoolExecutor(
            1,
            1,
            0,
            TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(MOST_WAITING),
            Thread.ofPlatform().name("failures").daemon().factory(),
            new ThreadPoolExecutor.DiscardPolicy());

    ErrorsInTheLog(FailureBook failures) {
        this.failures = failures;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        ILoggerFactory factory = LoggerFactory.getILoggerFactory();
        if (factory instanceof LoggerContext context) {
            setContext(context);
            setName("failures");
            start();
            context.getLogger(Logger.ROOT_LOGGER_NAME).addAppender(this);
        }
    }

    @Override
    protected void append(ILoggingEvent event) {
        if (event.getLevel().isGreaterOrEqual(Level.ERROR)
                && !event.getLoggerName().startsWith(OURSELVES)
                && event.getThrowableProxy() instanceof ThrowableProxy error) {
            aside.execute(() -> failures.write(event.getMessage(), error.getThrowable(), Optional.empty()));
        }
    }

    @Override
    public void stop() {
        super.stop();
        aside.shutdownNow();
    }
}
