package com.samwan.mysfa.ai;

import static com.samwan.mysfa.shared.security.TestJwts.as;
import static com.samwan.mysfa.shared.security.TestJwts.rep;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.samwan.mysfa.shared.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.ResourceAccessException;

@WebMvcTest(value = AiController.class, properties = "mysfa.assistant.rate-limit.requests-per-minute=2")
@Import({SecurityConfig.class, AiSecurityRules.class, AskRateLimiter.class})
class AiControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    SalesAssistant salesAssistant;

    @Test
    void returnsAssistantAnswer() throws Exception {
        when(salesAssistant.ask("What is a sales stage?")).thenReturn("A step in the pipeline.");

        mvc.perform(post("/ai/ask").with(rep())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"What is a sales stage?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("A step in the pipeline."));
    }

    @Test
    void rejectsBlankQuestion() throws Exception {
        mvc.perform(post("/ai/ask").with(rep())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"  \"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(salesAssistant);
    }

    @Test
    void returns503WhenModelIsUnreachable() throws Exception {
        when(salesAssistant.ask("hi")).thenThrow(new ResourceAccessException("Connection refused"));

        mvc.perform(post("/ai/ask").with(rep())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"hi\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("The AI model is not available right now."));
    }

    @Test
    void rejectsOversizedQuestion() throws Exception {
        mvc.perform(post("/ai/ask").with(rep())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"" + "x".repeat(2001) + "\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(salesAssistant);
    }

    @Test
    void rateLimitsEachUserSeparately() throws Exception {
        when(salesAssistant.ask("hi")).thenReturn("hello");
        var alice = as("alice", "SALES_REP");
        var bob = as("bob", "SALES_REP");

        for (int i = 0; i < 2; i++) {
            mvc.perform(ask().with(alice)).andExpect(status().isOk());
        }
        mvc.perform(ask().with(alice))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.status").value(429));
        mvc.perform(ask().with(bob)).andExpect(status().isOk());
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder ask() {
        return post("/ai/ask").contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"hi\"}");
    }
}
