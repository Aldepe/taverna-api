package io.github.aldepe.taverna.platform;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * The longest thing that somebody writes is the sheet of a monster, and it is far from this. What is bigger is not
 * read, so that one request cannot fill the memory, even before knowing who sends it. The images have their own limit.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class TextLimit extends OncePerRequestFilter {

    static final int MOST_BYTES = 1024 * 1024;

    /** They go straight to the disk, and only from whoever is signed in. */
    private static final String WHOLE_CAMPAIGNS = "/api/v1/campaign-files";

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        var type = request.getContentType();
        return type != null && type.startsWith(MediaType.MULTIPART_FORM_DATA_VALUE)
                || request.getMethod().equals(HttpMethod.POST.name())
                        && request.getRequestURI().equals(WHOLE_CAMPAIGNS);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var length = request.getContentLengthLong();
        if (length > MOST_BYTES) {
            response.setStatus(HttpStatus.CONTENT_TOO_LARGE.value());
            return;
        }
        chain.doFilter(length < 0 ? new Counted(request) : request, response);
    }

    /** Whoever does not say how long it is going to be can send only so much. */
    private static final class Counted extends HttpServletRequestWrapper {

        private Counted(HttpServletRequest request) {
            super(request);
        }

        @Override
        public ServletInputStream getInputStream() throws IOException {
            return new CountedStream(super.getInputStream());
        }

        @Override
        public BufferedReader getReader() throws IOException {
            return new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
        }
    }

    private static final class CountedStream extends ServletInputStream {

        private final ServletInputStream all;
        private int read;

        private CountedStream(ServletInputStream all) {
            this.all = all;
        }

        @Override
        public int read() throws IOException {
            var next = all.read();
            count(next < 0 ? 0 : 1);
            return next;
        }

        @Override
        public int read(byte[] into, int offset, int length) throws IOException {
            var some = all.read(into, offset, length);
            count(Math.max(0, some));
            return some;
        }

        private void count(int some) throws IOException {
            read += some;
            if (read > MOST_BYTES) {
                throw new IOException("Somebody has sent more than " + MOST_BYTES + " bytes");
            }
        }

        @Override
        public boolean isFinished() {
            return all.isFinished();
        }

        @Override
        public boolean isReady() {
            return all.isReady();
        }

        @Override
        public void setReadListener(ReadListener listener) {
            all.setReadListener(listener);
        }
    }
}
