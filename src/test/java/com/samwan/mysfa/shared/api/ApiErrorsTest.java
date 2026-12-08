package com.samwan.mysfa.shared.api;

import static com.samwan.mysfa.shared.security.TestJwts.admin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.samwan.mysfa.controllers.VisitModeController;
import com.samwan.mysfa.services.VisitModeService;
import com.samwan.mysfa.shared.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Every error carries a catalog {@code type} URI and {@code code} (docs/api/problems.md). */
@WebMvcTest(VisitModeController.class)
@Import({ApiExceptionHandler.class, SecurityConfig.class})
class ApiErrorsTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    VisitModeService service;

    @Test
    void notFound() throws Exception {
        expectProblem(mvc.perform(get("/visit-modes/42").with(admin())), 404, ProblemType.NOT_FOUND);
    }

    @Test
    void unknownPropertyIsRejectedAndNamed() throws Exception {
        expectProblem(post("{\"name\":\"Walk in\",\"bogus\":1}"), 400, ProblemType.MALFORMED_REQUEST)
                .andExpect(jsonPath("$.detail").value("Unknown property 'bogus'."));
    }

    @Test
    void invalidJson() throws Exception {
        expectProblem(post("{not json"), 400, ProblemType.MALFORMED_REQUEST);
    }

    @Test
    void validationListsFields() throws Exception {
        expectProblem(post("{\"name\":\"" + "x".repeat(151) + "\"}"), 400, ProblemType.VALIDATION_FAILED)
                .andExpect(jsonPath("$.errors.name").exists());
    }

    @Test
    void unsupportedMethod() throws Exception {
        expectProblem(mvc.perform(patch("/visit-modes/1").with(admin())
                .contentType(MediaType.APPLICATION_JSON).content("{}")), 405, ProblemType.METHOD_NOT_ALLOWED);
    }

    @Test
    void unsupportedMediaType() throws Exception {
        expectProblem(mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/visit-modes")
                .with(admin()).contentType(MediaType.TEXT_PLAIN).content("x")), 415, ProblemType.UNSUPPORTED_MEDIA_TYPE);
    }

    @Test
    void securityErrorsUseTheCatalogToo() throws Exception {
        expectProblem(mvc.perform(get("/visit-modes")), 401, ProblemType.UNAUTHENTICATED);
    }

    private ResultActions post(String body) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/visit-modes")
                .with(admin()).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static ResultActions expectProblem(ResultActions result, int status, ProblemType type) throws Exception {
        return result.andExpect(status().is(status))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value(type.type().toString()))
                .andExpect(jsonPath("$.code").value(type.code()))
                .andExpect(jsonPath("$.status").value(status));
    }
}
