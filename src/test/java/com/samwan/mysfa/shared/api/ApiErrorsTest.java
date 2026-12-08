package com.samwan.mysfa.shared.api;

import static com.samwan.mysfa.shared.security.TestJwts.admin;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.samwan.mysfa.reference.api.IndustryController;
import com.samwan.mysfa.reference.api.ReferenceSecurityRules;
import com.samwan.mysfa.reference.application.ReferenceItemService;
import com.samwan.mysfa.reference.domain.Industry;
import com.samwan.mysfa.shared.domain.AlreadyExistsException;
import com.samwan.mysfa.shared.domain.NotFoundException;
import com.samwan.mysfa.shared.domain.UuidV7;
import com.samwan.mysfa.shared.security.SecurityConfig;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Every error carries a catalog {@code type} URI and {@code code} (docs/api/problems.md). */
@WebMvcTest(IndustryController.class)
@Import({ApiExceptionHandler.class, MergePatcher.class, SecurityConfig.class, ReferenceSecurityRules.class})
class ApiErrorsTest {

    static final UUID ID = UuidV7.next();
    static final String ITEM = "/api/v1/industries/" + ID;

    @Autowired
    MockMvc mvc;

    @MockitoBean
    ReferenceItemService<Industry> industries;

    Industry retail;

    @BeforeEach
    void stub() {
        retail = new Industry(ID, "RETAIL", "Retail", null, true);
        // Run the controller's callback on the item, as the real service does inside its transaction.
        when(industries.update(eq(ID), any())).thenAnswer(call -> {
            Consumer<Industry> change = call.getArgument(1);
            change.accept(retail);
            return retail;
        });
    }

    @Test
    void notFound() throws Exception {
        UUID missing = UuidV7.next();
        when(industries.get(missing)).thenThrow(new NotFoundException("Industry", missing));
        expectProblem(mvc.perform(get("/api/v1/industries/" + missing).with(admin())), 404, ProblemType.NOT_FOUND)
                .andExpect(jsonPath("$.detail").value("Industry " + missing + " was not found."));
    }

    @Test
    void malformedIdIs400() throws Exception {
        expectProblem(mvc.perform(get("/api/v1/industries/42").with(admin())), 400, ProblemType.MALFORMED_REQUEST);
    }

    @Test
    void duplicateIsConflict() throws Exception {
        when(industries.create(any())).thenThrow(new AlreadyExistsException("Industry with code RETAIL already exists."));
        expectProblem(post("{\"code\":\"RETAIL\",\"name\":\"Retail\"}"), 409, ProblemType.CONFLICT);
    }

    @Test
    void databaseConstraintIsConflict() throws Exception {
        when(industries.create(any())).thenThrow(new DataIntegrityViolationException("duplicate key"));
        expectProblem(post("{\"code\":\"RETAIL\",\"name\":\"Retail\"}"), 409, ProblemType.CONFLICT)
                .andExpect(jsonPath("$.detail").value("The request conflicts with existing data."));
    }

    @Test
    void unknownPropertyIsRejectedAndNamed() throws Exception {
        expectProblem(post("{\"code\":\"RETAIL\",\"name\":\"Retail\",\"bogus\":1}"), 400, ProblemType.MALFORMED_REQUEST)
                .andExpect(jsonPath("$.detail").value("Unknown property 'bogus'."));
    }

    @Test
    void invalidJson() throws Exception {
        expectProblem(post("{not json"), 400, ProblemType.MALFORMED_REQUEST);
    }

    @Test
    void validationListsFields() throws Exception {
        expectProblem(post("{\"code\":\"retail\",\"name\":\"" + "x".repeat(101) + "\"}"), 400, ProblemType.VALIDATION_FAILED)
                .andExpect(jsonPath("$.errors.code").exists())
                .andExpect(jsonPath("$.errors.name").value("size must be between 0 and 100"));
    }

    @Test
    void patchWithoutIfMatchIs428() throws Exception {
        expectProblem(mvc.perform(patch(ITEM).with(admin())
                .contentType(JsonMergePatch.MEDIA_TYPE).content("{\"name\":\"Shops\"}")), 428, ProblemType.PRECONDITION_REQUIRED);
    }

    @Test
    void patchWithStaleETagIs412() throws Exception {
        expectProblem(patchItem("\"7\"", "{\"name\":\"Shops\"}"), 412, ProblemType.PRECONDITION_FAILED);
    }

    @Test
    void patchingAReadOnlyFieldIsRejected() throws Exception {
        expectProblem(patchItem("\"0\"", "{\"code\":\"SHOPS\"}"), 400, ProblemType.MALFORMED_REQUEST)
                .andExpect(jsonPath("$.detail").value("Property 'code' does not exist or cannot be changed."));
    }

    @Test
    void patchResultIsValidated() throws Exception {
        expectProblem(patchItem("\"0\"", "{\"name\":null,\"active\":null}"), 400, ProblemType.VALIDATION_FAILED)
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.active").exists());
    }

    @Test
    void patchMustBeAnObject() throws Exception {
        expectProblem(patchItem("\"0\"", "[1]"), 400, ProblemType.MALFORMED_REQUEST);
    }

    @Test
    void patchNeedsMergePatchMediaType() throws Exception {
        expectProblem(mvc.perform(patch(ITEM).with(admin()).header("If-Match", "\"0\"")
                .contentType(MediaType.APPLICATION_JSON).content("{}")), 415, ProblemType.UNSUPPORTED_MEDIA_TYPE);
    }

    @Test
    void unsupportedMethod() throws Exception {
        expectProblem(mvc.perform(put(ITEM).with(admin())
                .contentType(MediaType.APPLICATION_JSON).content("{}")), 405, ProblemType.METHOD_NOT_ALLOWED);
    }

    @Test
    void unsupportedMediaType() throws Exception {
        expectProblem(mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/industries")
                .with(admin()).contentType(MediaType.TEXT_PLAIN).content("x")), 415, ProblemType.UNSUPPORTED_MEDIA_TYPE);
    }

    @Test
    void securityErrorsUseTheCatalogToo() throws Exception {
        expectProblem(mvc.perform(get("/api/v1/industries")), 401, ProblemType.UNAUTHENTICATED);
    }

    private ResultActions post(String body) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/industries")
                .with(admin()).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions patchItem(String ifMatch, String body) throws Exception {
        return mvc.perform(patch(ITEM).with(admin()).header("If-Match", ifMatch)
                .contentType(JsonMergePatch.MEDIA_TYPE).content(body));
    }

    private static ResultActions expectProblem(ResultActions result, int status, ProblemType type) throws Exception {
        return result.andExpect(status().is(status))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value(type.type().toString()))
                .andExpect(jsonPath("$.code").value(type.code()))
                .andExpect(jsonPath("$.status").value(status));
    }
}
