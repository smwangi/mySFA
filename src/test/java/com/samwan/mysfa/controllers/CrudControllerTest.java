package com.samwan.mysfa.controllers;

import static com.samwan.mysfa.shared.security.TestJwts.admin;
import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.samwan.mysfa.model.Opportunities;
import com.samwan.mysfa.shared.api.ApiExceptionHandler;
import com.samwan.mysfa.shared.security.SecurityConfig;
import com.samwan.mysfa.services.OpportunityService;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Tests the legacy generic {@link CrudController} through one of the resources that still use it.
 * Deleted with the controller once the pipeline context replaces opportunities (Phase 8).
 */
@WebMvcTest(value = OpportunityController.class, properties = "spring.mvc.problemdetails.enabled=true")
@Import({ApiExceptionHandler.class, SecurityConfig.class})
class CrudControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    OpportunityService service;

    @Test
    void listReturnsAllRowsWithoutFilter() throws Exception {
        when(service.fetchAll(null)).thenReturn(List.of(opportunity(1L, "Sales"), opportunity(2L, "Admins")));

        mvc.perform(get("/opportunities").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].opportunityId").value(1));
    }

    @Test
    void listPassesActiveFilter() throws Exception {
        when(service.fetchAll(false)).thenReturn(List.of(opportunity(3L, "Retired")));

        mvc.perform(get("/opportunities").with(admin()).param("active", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].opportunityId").value(3));
    }

    @Test
    void getReturnsRow() throws Exception {
        when(service.fetchOne(1L)).thenReturn(opportunity(1L, "Sales"));

        mvc.perform(get("/opportunities/1").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.opportunityId").value(1));
    }

    @Test
    void getMissingRowIs404ProblemDetail() throws Exception {
        mvc.perform(get("/opportunities/42").with(admin()))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("No record with id 42"));
    }

    @Test
    void createReturns201WithLocation() throws Exception {
        when(service.create(any(Opportunities.class))).thenReturn(opportunity(51L, "Field"));

        mvc.perform(post("/opportunities").with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"oName\":\"Field\",\"isactive\":1}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/opportunities/51")))
                .andExpect(jsonPath("$.opportunityId").value(51));
    }

    @Test
    void createRejectsInvalidBody() throws Exception {
        String tooLong = "x".repeat(151); // Opportunities.name is @Size(max = 150)

        mvc.perform(post("/opportunities").with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"oName\":\"" + tooLong + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.oName").value("size must be between 0 and 100"));
        verifyNoInteractions(service);
    }

    @Test
    void replaceReturnsUpdatedRow() throws Exception {
        when(service.replace(eq(1L), any(Opportunities.class))).thenReturn(Optional.of(opportunity(1L, "Sales team")));

        mvc.perform(put("/opportunities/1").with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"oName\":\"Sales team\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.opportunityId").value(1));
        verify(service).replace(eq(1L), any(Opportunities.class));
    }

    @Test
    void replaceMissingRowIs404() throws Exception {
        when(service.replace(eq(42L), any(Opportunities.class))).thenReturn(Optional.empty());

        mvc.perform(put("/opportunities/42").with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"oName\":\"Ghost\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteReturns204() throws Exception {
        when(service.delete(1L)).thenReturn(true);

        mvc.perform(delete("/opportunities/1").with(admin()))
                .andExpect(status().isNoContent());
        verify(service).delete(1L);
    }

    @Test
    void deleteMissingOrAlreadyDeletedRowIs404() throws Exception {
        when(service.delete(42L)).thenReturn(false);

        mvc.perform(delete("/opportunities/42").with(admin()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("No record with id 42"));
    }

    private static Opportunities opportunity(Long id, String name) {
        Opportunities opportunity = new Opportunities(id);
        opportunity.setOName(name);
        return opportunity;
    }
}
