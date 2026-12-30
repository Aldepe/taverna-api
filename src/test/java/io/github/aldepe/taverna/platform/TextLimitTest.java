package io.github.aldepe.taverna.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class TextLimitTest {

    private final TextLimit limit = new TextLimit();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final MockFilterChain chain = new MockFilterChain();

    @Test
    void whatPeopleWriteGoesOn() throws Exception {
        var request = request("application/json", TextLimit.MOST_BYTES);

        limit.doFilter(request, response, chain);

        assertThat(chain.getRequest()).isSameAs(request);
    }

    @Test
    void whatIsTooLongIsNotEvenRead() throws Exception {
        limit.doFilter(request("application/json", TextLimit.MOST_BYTES + 1), response, chain);

        assertThat(chain.getRequest()).isNull();
        assertThat(response.getStatus()).isEqualTo(413);
    }

    @Test
    void whoeverDoesNotSayHowLongItIsCanOnlySendSoMuch() throws Exception {
        limit.doFilter(withoutLength(TextLimit.MOST_BYTES), response, chain);
        assertThat(received().getInputStream().readAllBytes()).hasSize(TextLimit.MOST_BYTES);

        var another = new MockFilterChain();
        limit.doFilter(withoutLength(TextLimit.MOST_BYTES + 1), response, another);
        var body = ((HttpServletRequest) another.getRequest()).getInputStream();
        assertThatThrownBy(body::readAllBytes).isInstanceOf(IOException.class);
    }

    @Test
    void theImagesHaveTheirOwnLimit() throws Exception {
        limit.doFilter(request("multipart/form-data; boundary=x", TextLimit.MOST_BYTES * 3), response, chain);

        assertThat(chain.getRequest()).isNotNull();
    }

    private HttpServletRequest received() {
        return (HttpServletRequest) chain.getRequest();
    }

    private static MockHttpServletRequest request(String type, int length) {
        var request = new MockHttpServletRequest("POST", "/api/v1/campaigns");
        request.setContentType(type);
        request.setContent(new byte[length]);
        return request;
    }

    private static MockHttpServletRequest withoutLength(int length) {
        var request = new MockHttpServletRequest("POST", "/api/v1/campaigns") {
            @Override
            public long getContentLengthLong() {
                return -1;
            }
        };
        request.setContentType("application/json");
        request.setContent(new byte[length]);
        return request;
    }
}
