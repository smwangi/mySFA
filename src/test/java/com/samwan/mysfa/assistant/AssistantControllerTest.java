package com.samwan.mysfa.assistant;

import static com.samwan.mysfa.shared.security.TestJwts.as;
import static com.samwan.mysfa.shared.security.TestJwts.rep;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.samwan.mysfa.assistant.api.AskRateLimiter;
import com.samwan.mysfa.assistant.api.AssistantController;
import com.samwan.mysfa.assistant.api.AssistantSecurityRules;
import com.samwan.mysfa.assistant.application.AssistantService;
import com.samwan.mysfa.assistant.domain.Conversation;
import com.samwan.mysfa.shared.api.ApiExceptionHandler;
import com.samwan.mysfa.shared.domain.UuidV7;
import com.samwan.mysfa.shared.security.SecurityConfig;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Request limits of the assistant API: size, rate, empty decisions. */
@WebMvcTest(value = AssistantController.class, properties = "mysfa.assistant.rate-limit.requests-per-minute=2")
@Import({SecurityConfig.class, AssistantSecurityRules.class, AskRateLimiter.class, ApiExceptionHandler.class})
class AssistantControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    AssistantService assistant;

    @BeforeEach
    void answer() {
        when(assistant.start(any())).thenReturn(new AssistantService.Turn(
                new Conversation(UuidV7.next(), "someone", "hi", Instant.now()), "hello", List.of()));
    }

    @Test
    void rejectsBlankAndOversizedQuestions() throws Exception {
        mvc.perform(start("  ").with(rep())).andExpect(status().isBadRequest());
        mvc.perform(start("x".repeat(2001)).with(rep())).andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/assistant/conversations/" + UuidV7.next() + "/decisions").with(rep())
                .contentType(MediaType.APPLICATION_JSON).content("{\"decisions\":[]}")).andExpect(status().isBadRequest());
        verifyNoInteractions(assistant);
    }

    @Test
    void rateLimitsEachUserSeparately() throws Exception {
        var alice = as("alice", "SALES_REP");
        var bob = as("bob", "SALES_REP");
        for (int i = 0; i < 2; i++) {
            mvc.perform(start("hi").with(alice)).andExpect(status().isCreated());
        }
        mvc.perform(start("hi").with(alice))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.status").value(429));
        mvc.perform(start("hi").with(bob)).andExpect(status().isCreated());
    }

    private static MockHttpServletRequestBuilder start(String question) {
        return post("/api/v1/assistant/conversations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"question\":\"" + question + "\"}");
    }
}
