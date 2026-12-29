package io.github.aldepe.taverna.platform;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Counts how often something is tried, so that guessing takes too long to be worth it.
 *
 * <p>It lives in memory because there is only one server. With several, the counts would have to go to the database.
 */
@Component
public class AttemptLimiter {

    public static final Duration WINDOW = Duration.ofMinutes(15);

    private static final int MAX_COUNTERS = 50_000;

    private final Cache<String, AtomicInteger> attempts;

    @Autowired
    AttemptLimiter() {
        this(Ticker.systemTicker());
    }

    AttemptLimiter(Ticker ticker) {
        this.attempts = Caffeine.newBuilder()
                .ticker(ticker)
                .expireAfterWrite(WINDOW)
                .maximumSize(MAX_COUNTERS)
                .build();
    }

    /** The count starts with the first attempt and is forgotten 15 minutes later. */
    public void count(String what, int limit) {
        if (attempts.get(what, key -> new AtomicInteger()).incrementAndGet() > limit) {
            throw new TooManyAttemptsException();
        }
    }

    public void forget(String what) {
        attempts.invalidate(what);
    }
}
