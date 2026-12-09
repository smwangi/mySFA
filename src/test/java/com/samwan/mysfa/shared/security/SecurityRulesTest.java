package com.samwan.mysfa.shared.security;

import static com.samwan.mysfa.shared.security.TestJwts.admin;
import static com.samwan.mysfa.shared.security.TestJwts.integration;
import static com.samwan.mysfa.shared.security.TestJwts.manager;
import static com.samwan.mysfa.shared.security.TestJwts.rep;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.eq;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.samwan.mysfa.assistant.api.AssistantController;
import com.samwan.mysfa.assistant.api.AssistantSecurityRules;
import com.samwan.mysfa.assistant.api.AskRateLimiter;
import com.samwan.mysfa.assistant.application.AssistantService;
import com.samwan.mysfa.assistant.domain.Conversation;
import com.samwan.mysfa.reference.api.IndustryController;
import com.samwan.mysfa.reference.api.ReferenceSecurityRules;
import com.samwan.mysfa.reference.application.ReferenceItemService;
import com.samwan.mysfa.reference.domain.Industry;
import com.samwan.mysfa.shared.api.ApiExceptionHandler;
import com.samwan.mysfa.shared.api.JsonMergePatch;
import com.samwan.mysfa.shared.api.MergePatcher;
import com.samwan.mysfa.shared.domain.UuidV7;
import java.util.List;
import java.util.UUID;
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
@WebMvcTest(controllers = {IndustryController.class, AssistantController.class},
        properties = "mysfa.assistant.rate-limit.requests-per-minute=1000")
@Import({SecurityConfig.class, ReferenceSecurityRules.class, AssistantSecurityRules.class,
        ApiExceptionHandler.class, MergePatcher.class, AskRateLimiter.class})
class SecurityRulesTest {

    static final UUID ID = UuidV7.next();
    static final String ITEM = "/api/v1/industries/" + ID;

    @Autowired
    MockMvc mvc;

    @MockitoBean
    ReferenceItemService<Industry> industries;

    @MockitoBean
    AssistantService assistant;

    @BeforeEach
    void stubServices() {
        Industry industry = new Industry(ID, "RETAIL", "Retail", null, true);
        when(industries.list(any(), any(), anyInt())).thenReturn(List.of(industry));
        when(industries.get(ID)).thenReturn(industry);
        when(industries.create(any())).thenReturn(industry);
        when(industries.update(eq(ID), any())).thenReturn(industry);
        when(assistant.start(any())).thenReturn(new AssistantService.Turn(
                new Conversation(UuidV7.next(), "someone", "hi", java.time.Instant.now()), "answer", List.of()));
    }

    @Test
    void anonymousRequestsAre401ProblemDetailsWithBearerChallenge() throws Exception {
        mvc.perform(get("/api/v1/industries"))
                .andExpect(status().isUnauthorized())
                // RFC 6750 challenge; Spring Security also points to RFC 9728 resource metadata.
                .andExpect(header().string("WWW-Authenticate", startsWith("Bearer")))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.instance").value("/api/v1/industries"));
    }

    @Test
    void everyRoleCanReadReferenceData() throws Exception {
        for (var caller : List.of(admin(), manager(), rep(), integration())) {
            mvc.perform(get("/api/v1/industries").with(caller)).andExpect(status().isOk());
            mvc.perform(get(ITEM).with(caller)).andExpect(status().isOk());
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
            mvc.perform(ask().with(caller)).andExpect(status().isCreated());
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
                post("/api/v1/industries").contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"X\",\"name\":\"x\"}"),
                patch(ITEM).contentType(JsonMergePatch.MEDIA_TYPE).header("If-Match", "\"0\"").content("{\"name\":\"x\"}"),
                delete(ITEM).header("If-Match", "\"0\""));
    }

    private static MockHttpServletRequestBuilder ask() {
        return post("/api/v1/assistant/conversations").contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"hi\"}");
    }
}
