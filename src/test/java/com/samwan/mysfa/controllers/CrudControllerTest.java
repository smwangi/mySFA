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

import com.samwan.mysfa.model.Usergroups;
import com.samwan.mysfa.shared.api.ApiExceptionHandler;
import com.samwan.mysfa.shared.security.SecurityConfig;
import com.samwan.mysfa.services.RoleService;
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
 * Deleted with the controller once the identity and pipeline contexts replace those resources.
 */
@WebMvcTest(value = RoleController.class, properties = "spring.mvc.problemdetails.enabled=true")
@Import({ApiExceptionHandler.class, SecurityConfig.class})
class CrudControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    RoleService service;

    @Test
    void listReturnsAllRowsWithoutFilter() throws Exception {
        when(service.fetchAll(null)).thenReturn(List.of(role(1L, "Sales"), role(2L, "Admins")));

        mvc.perform(get("/roles").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].groupId").value(1));
    }

    @Test
    void listPassesActiveFilter() throws Exception {
        when(service.fetchAll(false)).thenReturn(List.of(role(3L, "Retired")));

        mvc.perform(get("/roles").with(admin()).param("active", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].groupId").value(3));
    }

    @Test
    void getReturnsRow() throws Exception {
        when(service.fetchOne(1L)).thenReturn(role(1L, "Sales"));

        mvc.perform(get("/roles/1").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groupId").value(1));
    }

    @Test
    void getMissingRowIs404ProblemDetail() throws Exception {
        mvc.perform(get("/roles/42").with(admin()))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("No record with id 42"));
    }

    @Test
    void createReturns201WithLocation() throws Exception {
        when(service.create(any(Usergroups.class))).thenReturn(role(51L, "Field"));

        mvc.perform(post("/roles").with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"gName\":\"Field\",\"isactive\":1}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/roles/51")))
                .andExpect(jsonPath("$.groupId").value(51));
    }

    @Test
    void createRejectsInvalidBody() throws Exception {
        String tooLong = "x".repeat(151); // Usergroups.name is @Size(max = 150)

        mvc.perform(post("/roles").with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"gName\":\"" + tooLong + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.gName").value("size must be between 1 and 20"));
        verifyNoInteractions(service);
    }

    @Test
    void replaceReturnsUpdatedRow() throws Exception {
        when(service.replace(eq(1L), any(Usergroups.class))).thenReturn(Optional.of(role(1L, "Sales team")));

        mvc.perform(put("/roles/1").with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"gName\":\"Sales team\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groupId").value(1));
        verify(service).replace(eq(1L), any(Usergroups.class));
    }

    @Test
    void replaceMissingRowIs404() throws Exception {
        when(service.replace(eq(42L), any(Usergroups.class))).thenReturn(Optional.empty());

        mvc.perform(put("/roles/42").with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"gName\":\"Ghost\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteReturns204() throws Exception {
        when(service.delete(1L)).thenReturn(true);

        mvc.perform(delete("/roles/1").with(admin()))
                .andExpect(status().isNoContent());
        verify(service).delete(1L);
    }

    @Test
    void deleteMissingOrAlreadyDeletedRowIs404() throws Exception {
        when(service.delete(42L)).thenReturn(false);

        mvc.perform(delete("/roles/42").with(admin()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("No record with id 42"));
    }

    private static Usergroups role(Long id, String name) {
        return new Usergroups(id, name);
    }
}
