package io.github.aldepe.taverna;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The web is built from docs/openapi.json, so a change in the API has to show up in that file.
 *
 * <p>To accept a change: ./mvnw test -Dtest=ApiContractTest -Dcontract.update=true
 */
@IntegrationTest
class ApiContractTest {

    private static final Path CONTRACT = Path.of("docs/openapi.json");

    @Autowired
    MockMvc mvc;

    @Test
    void theContractSaysWhatTheCodeDoes() throws Exception {
        var answer = mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        var current = answer.replace("\r\n", "\n") + "\n";
        if (Boolean.getBoolean("contract.update")) {
            Files.writeString(CONTRACT, current);
        }
        assertThat(current).isEqualTo(Files.readString(CONTRACT).replace("\r\n", "\n"));
    }
}
