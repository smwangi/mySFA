package com.samwan.mysfa.ai;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.ResourceAccessException;

@WebMvcTest(AiController.class)
class AiControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    SalesAssistant salesAssistant;

    @Test
    void returnsAssistantAnswer() throws Exception {
        when(salesAssistant.ask("What is a sales stage?")).thenReturn("A step in the pipeline.");

        mvc.perform(post("/ai/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"What is a sales stage?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("A step in the pipeline."));
    }

    @Test
    void rejectsBlankQuestion() throws Exception {
        mvc.perform(post("/ai/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"  \"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(salesAssistant);
    }

    @Test
    void returns503WhenModelIsUnreachable() throws Exception {
        when(salesAssistant.ask("hi")).thenThrow(new ResourceAccessException("Connection refused"));

        mvc.perform(post("/ai/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"hi\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("The AI model is not available right now."));
    }
}
