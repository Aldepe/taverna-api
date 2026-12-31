package io.github.aldepe.taverna;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import jakarta.servlet.http.Cookie;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import tools.jackson.databind.json.JsonMapper;

/** A device with its own cookies and its own address in the network. */
public class Browser {

    private static final JsonMapper JSON = JsonMapper.shared();
    private static final String CSRF_COOKIE = "XSRF-TOKEN";
    private static final String CSRF_HEADER = "X-XSRF-TOKEN";

    private final MockMvc mvc;
    private final Map<String, Cookie> cookies = new HashMap<>();
    private final String address;

    public Browser(MockMvc mvc) {
        this(mvc, randomAddress());
    }

    public Browser(MockMvc mvc, String address) {
        this.mvc = mvc;
        this.address = address;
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
        var request = request(method, path);
        if (method != HttpMethod.GET) {
            request.header(CSRF_HEADER, cookies.get(CSRF_COOKIE).getValue());
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(body));
        }
        return perform(request);
    }

    /** Sends some files, and next to them some fields. What is not a text travels as JSON. */
    public ResultActions upload(String path, Map<String, byte[]> files, Map<String, Object> fields) throws Exception {
        return upload(HttpMethod.POST, path, files, fields);
    }

    public ResultActions upload(HttpMethod method, String path, Map<String, byte[]> files, Map<String, Object> fields)
            throws Exception {
        var request = multipart(method, path);
        files.forEach((name, content) -> request.file(new MockMultipartFile(name, "a file", null, content)));
        fields.forEach((name, value) -> {
            if (value instanceof String text) {
                request.param(name, text);
            } else {
                request.file(new MockMultipartFile(
                        name, "", MediaType.APPLICATION_JSON_VALUE, JSON.writeValueAsBytes(value)));
            }
        });
        request.header(CSRF_HEADER, cookies.get(CSRF_COOKIE).getValue());
        return perform(request);
    }

    /** Sends a file as it is, without anything around it. */
    public ResultActions sendFile(String path, byte[] content) throws Exception {
        return perform(request(HttpMethod.POST, path)
                .header(CSRF_HEADER, cookies.get(CSRF_COOKIE).getValue())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .content(content));
    }

    /** What another website could get this browser to do. */
    public ResultActions sendWithoutToken(HttpMethod method, String path) throws Exception {
        return perform(request(method, path));
    }

    private ResultActions perform(AbstractMockHttpServletRequestBuilder<?> request) throws Exception {
        request.header(HttpHeaders.USER_AGENT, "Browser of " + address);
        request.with(sent -> {
            sent.setRemoteAddr(address);
            return sent;
        });
        if (!cookies.isEmpty()) {
            request.cookie(cookies.values().toArray(Cookie[]::new));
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

    /** For the connections that do not go through the simulated requests. */
    public Map<String, String> cookies() {
        return cookies.values().stream().collect(Collectors.toMap(Cookie::getName, Cookie::getValue));
    }

    private static String randomAddress() {
        var random = ThreadLocalRandom.current();
        return "10.%d.%d.%d".formatted(random.nextInt(256), random.nextInt(256), random.nextInt(1, 255));
    }
}
