package io.github.aldepe.taverna.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

class ApiErrorHandlerTest {

    @RestController
    static class Trouble {

        @PostMapping("/cut")
        void cut() {
            throw new MultipartException("Failed to parse multipart servlet request");
        }

        @PostMapping("/too-big")
        void tooBig() {
            throw new MaxUploadSizeExceededException(20);
        }

        @PostMapping("/broken")
        void broken() {
            throw new IllegalStateException("The secret of Nerea is not here");
        }
    }

    private final List<String> failures = new ArrayList<>();
    private final MockMvc web = MockMvcBuilders.standaloneSetup(new Trouble())
            .setControllerAdvice(new ApiErrorHandler((doing, error, who) -> {
                failures.add(doing);
                return "K7F2";
            }))
            .build();

    @Test
    void whatNobodyExpectedHasACodeAndSaysNothingElse() throws Exception {
        web.perform(post("/broken"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("K7F2"))
                .andExpect(content().string(not(containsString("Nerea"))));

        assertThat(failures).containsExactly("POST /broken");
    }

    /** It is not a failure of Taverna, so nobody has to look at it. */
    @Test
    void anUploadThatDoesNotArriveWellIsOfWhoeverSendsIt() throws Exception {
        web.perform(post("/cut")).andExpect(status().isBadRequest());
        web.perform(post("/too-big")).andExpect(status().isContentTooLarge());

        assertThat(failures).isEmpty();
    }
}
