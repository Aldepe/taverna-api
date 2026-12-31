package io.github.aldepe.taverna.platform;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.web.context.NullSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = WebClientTest.NoController.class)
@Import({SecurityConfiguration.class, WebClientConfiguration.class, WebClientTest.NobodyIsSignedIn.class})
class WebClientTest {

    static class NoController {}

    @TestConfiguration(proxyBeanMethods = false)
    static class NobodyIsSignedIn {

        @Bean
        SecurityContextRepository whoIsSignedIn() {
            return new NullSecurityContextRepository();
        }
    }

    private static final String PAGE = "<title>Taverna</title>";

    @TempDir
    static Path web;

    @Autowired
    MockMvc mvc;

    @MockitoBean
    FailureBook failures;

    @MockitoBean
    Stopwatch stopwatch;

    @DynamicPropertySource
    static void aBuiltWeb(DynamicPropertyRegistry properties) throws IOException {
        Files.writeString(web.resolve("index.html"), PAGE);
        Files.writeString(web.resolve("main-5XK2QW7A.js"), "start()");
        Files.createDirectories(web.resolve("media"));
        Files.writeString(web.resolve("media/font-9QK1.woff2"), "font");
        properties.add("taverna.web-root", web::toString);
    }

    @Test
    void theAddressAloneOpensThePage() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk()).andExpect(forwardedUrl("/index.html"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/index.html", "/campaigns", "/campaigns/3/scenes/12"})
    void everyScreenGetsThePageAndIsNeverOutOfDate(String path) throws Exception {
        mvc.perform(get(path))
                .andExpect(status().isOk())
                .andExpect(content().string(PAGE))
                .andExpect(header().string("Cache-Control", "no-cache"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/main-5XK2QW7A.js", "/media/font-9QK1.woff2"})
    void filesWithAHashAreKeptByTheBrowser(String path) throws Exception {
        mvc.perform(get(path))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("immutable")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/main-OLD.js", "/media/missing.woff2", "/favicon.ico"})
    void aMissingFileIsNotReplacedByThePage(String path) throws Exception {
        mvc.perform(get(path)).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/../secret.txt", "/%2e%2e/secret.txt", "/media/..%2f..%2fsecret.txt"})
    void nothingOutsideTheFolderIsServed(String path) throws Exception {
        Files.writeString(web.resolveSibling("secret.txt"), "secret");

        mvc.perform(get(java.net.URI.create(path))).andExpect(status().is4xxClientError());
    }
}
