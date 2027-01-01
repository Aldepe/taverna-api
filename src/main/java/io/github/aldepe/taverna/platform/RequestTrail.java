package io.github.aldepe.taverna.platform;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.concurrent.ThreadLocalRandom;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Everything that a request leaves in the log has the same mark, and the answer has it too. It also times them. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class RequestTrail extends OncePerRequestFilter {

    static final String HEADER = "X-Request-Id";

    /** The name that it has in the log. */
    static final String MARK = "request";

    /** Reading or writing something, and not bringing an image or a whole campaign. */
    private static final String WHAT_COUNTS = MediaType.APPLICATION_JSON_VALUE;

    private final Stopwatch stopwatch;

    RequestTrail(Stopwatch stopwatch) {
        this.stopwatch = stopwatch;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var asked = System.nanoTime();
        var mark = HexFormat.of().toHexDigits(ThreadLocalRandom.current().nextInt());
        MDC.put(MARK, mark);
        response.setHeader(HEADER, mark);
        try {
            chain.doFilter(request, response);
            if (counts(request, response)) {
                stopwatch.answered(Duration.ofNanos(System.nanoTime() - asked));
            }
        } finally {
            MDC.remove(MARK);
        }
    }

    private static boolean counts(HttpServletRequest request, HttpServletResponse response) {
        var sent = request.getContentType();
        var answered = response.getContentType();
        return request.getRequestURI().startsWith("/api/")
                && (sent == null || sent.startsWith(WHAT_COUNTS))
                && (answered == null || answered.startsWith(WHAT_COUNTS));
    }
}
