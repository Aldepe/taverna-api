package io.github.aldepe.taverna.status.infrastructure.rest;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.aldepe.taverna.status.application.ReadServerHistory;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.CannotCreateTransactionException;

@WebMvcTest(StatusController.class)
@AutoConfigureMockMvc(addFilters = false)
class StatusFailureTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    ReadServerHistory readServerHistory;

    @Test
    void saysTheDatabaseIsDownWithoutGivingDetails() throws Exception {
        when(readServerHistory.execute())
                .thenThrow(new CannotCreateTransactionException("Connection to 127.0.0.1:5440 refused"));

        mvc.perform(get("/api/v1/status"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("The database is not responding."))
                .andExpect(content().string(not(containsString("5440"))));
    }

    @Test
    void saysItIsStillStartingUntilTheFirstStartIsSaved() throws Exception {
        when(readServerHistory.execute()).thenReturn(Optional.empty());

        mvc.perform(get("/api/v1/status"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("The server is still starting."));
    }
}
