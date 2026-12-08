package com.samwan.mysfa.shared.security;

import static com.samwan.mysfa.shared.security.TestJwts.admin;
import static com.samwan.mysfa.shared.security.TestJwts.integration;
import static com.samwan.mysfa.shared.security.TestJwts.manager;
import static com.samwan.mysfa.shared.security.TestJwts.rep;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.samwan.mysfa.ai.AiController;
import com.samwan.mysfa.ai.AskRateLimiter;
import com.samwan.mysfa.ai.SalesAssistant;
import com.samwan.mysfa.controllers.ApiExceptionHandler;
import com.samwan.mysfa.controllers.VisitModeController;
import com.samwan.mysfa.model.VisitModes;
import com.samwan.mysfa.services.VisitModeService;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The role matrix of {@link SecurityConfig}: who may call what, and the 401/403 response format. */
@WebMvcTest(controllers = {VisitModeController.class, AiController.class},
        properties = "mysfa.assistant.rate-limit.requests-per-minute=1000")
@Import({SecurityConfig.class, ApiExceptionHandler.class, AskRateLimiter.class})
class SecurityRulesTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    VisitModeService visitModes;

    @MockitoBean
    SalesAssistant assistant;

    @BeforeEach
    void stubServices() {
        VisitModes mode = new VisitModes(1L);
        when(visitModes.fetchAll(any())).thenReturn(List.of(mode));
        when(visitModes.fetchOne(1L)).thenReturn(mode);
        when(visitModes.create(any())).thenReturn(mode);
        when(visitModes.replace(any(), any())).thenReturn(Optional.of(mode));
        when(visitModes.delete(1L)).thenReturn(true);
        when(assistant.ask(any())).thenReturn("answer");
    }

    @Test
    void anonymousRequestsAre401ProblemDetailsWithBearerChallenge() throws Exception {
        mvc.perform(get("/visit-modes"))
                .andExpect(status().isUnauthorized())
                // RFC 6750 challenge; Spring Security also points to RFC 9728 resource metadata.
                .andExpect(header().string("WWW-Authenticate", startsWith("Bearer")))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.instance").value("/visit-modes"));
    }

    @Test
    void everyRoleCanReadReferenceData() throws Exception {
        for (var caller : List.of(admin(), manager(), rep(), integration())) {
            mvc.perform(get("/visit-modes").with(caller)).andExpect(status().isOk());
            mvc.perform(get("/visit-modes/1").with(caller)).andExpect(status().isOk());
        }
    }

    @Test
    void onlyAdminCanChangeReferenceData() throws Exception {
        for (var caller : List.of(manager(), rep(), integration())) {
            for (var request : writes()) {
                mvc.perform(request.with(caller))
                        .andExpect(status().isForbidden())
                        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                        .andExpect(jsonPath("$.status").value(403));
            }
        }
        mvc.perform(writes().get(0).with(admin())).andExpect(status().isCreated());
        mvc.perform(writes().get(1).with(admin())).andExpect(status().isOk());
        mvc.perform(writes().get(2).with(admin())).andExpect(status().isNoContent());
    }

    @Test
    void assistantIsForStaffOnly() throws Exception {
        for (var caller : List.of(admin(), manager(), rep())) {
            mvc.perform(ask().with(caller)).andExpect(status().isOk());
        }
        mvc.perform(ask().with(integration())).andExpect(status().isForbidden());
        mvc.perform(ask()).andExpect(status().isUnauthorized());
    }

    @Test
    void unknownEndpointsAreDeniedByDefault() throws Exception {
        mvc.perform(get("/users")).andExpect(status().isUnauthorized());
        mvc.perform(get("/users").with(admin())).andExpect(status().isForbidden());
    }

    private static List<MockHttpServletRequestBuilder> writes() {
        return List.of(
                post("/visit-modes").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"x\"}"),
                put("/visit-modes/1").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"x\"}"),
                delete("/visit-modes/1"));
    }

    private static MockHttpServletRequestBuilder ask() {
        return post("/ai/ask").contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"hi\"}");
    }
}
