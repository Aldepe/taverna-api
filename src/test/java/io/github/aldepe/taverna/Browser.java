package io.github.aldepe.taverna;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import jakarta.servlet.http.Cookie;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

/** A device with its own cookies and its own address in the network. */
public class Browser {

    private static final JsonMapper JSON = JsonMapper.shared();
    private static final String CSRF_COOKIE = "XSRF-TOKEN";

    private final MockMvc mvc;
    private final Map<String, Cookie> cookies = new HashMap<>();
    private final String address = randomAddress();

    public Browser(MockMvc mvc) {
        this.mvc = mvc;
    }

    public ResultActions get(String path) throws Exception {
        return send(HttpMethod.GET, path, null);
    }

    public ResultActions post(String path, Object body) throws Exception {
        return send(HttpMethod.POST, path, body);
    }

    public ResultActions put(String path, Object body) throws Exception {
        return send(HttpMethod.PUT, path, body);
    }

    public ResultActions delete(String path) throws Exception {
        return send(HttpMethod.DELETE, path, null);
    }

    public ResultActions send(HttpMethod method, String path, Object body) throws Exception {
        if (method != HttpMethod.GET && !cookies.containsKey(CSRF_COOKIE)) {
            // The web always asks who is signed in before anything else, and this cookie comes with the answer.
            get("/api/v1/session");
        }
        var request = request(method, path).header(HttpHeaders.USER_AGENT, "Browser of " + address);
        if (method != HttpMethod.GET) {
            request.header("X-XSRF-TOKEN", cookies.get(CSRF_COOKIE).getValue());
        }
        request.with(sent -> {
            sent.setRemoteAddr(address);
            return sent;
        });
        if (!cookies.isEmpty()) {
            request.cookie(cookies.values().toArray(Cookie[]::new));
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(body));
        }
        var result = mvc.perform(request);
        for (var cookie : result.andReturn().getResponse().getCookies()) {
            if (cookie.getMaxAge() == 0) {
                cookies.remove(cookie.getName());
            } else {
                cookies.put(cookie.getName(), cookie);
            }
        }
        return result;
    }

    private static String randomAddress() {
        var random = ThreadLocalRandom.current();
        return "10.%d.%d.%d".formatted(random.nextInt(256), random.nextInt(256), random.nextInt(1, 255));
    }
}
