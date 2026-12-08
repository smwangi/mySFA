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

import com.samwan.mysfa.model.VisitModes;
import com.samwan.mysfa.shared.api.ApiExceptionHandler;
import com.samwan.mysfa.shared.security.SecurityConfig;
import com.samwan.mysfa.services.VisitModeService;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Tests the shared {@link CrudController} behaviour through one concrete subclass. */
@WebMvcTest(value = VisitModeController.class, properties = "spring.mvc.problemdetails.enabled=true")
@Import({ApiExceptionHandler.class, SecurityConfig.class})
class CrudControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    VisitModeService service;

    @Test
    void listReturnsAllRowsWithoutFilter() throws Exception {
        when(service.fetchAll(null)).thenReturn(List.of(mode(1L, "Walk in"), mode(2L, "Planned")));

        mvc.perform(get("/visit-modes").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Walk in"));
    }

    @Test
    void listPassesActiveFilter() throws Exception {
        when(service.fetchAll(false)).thenReturn(List.of(mode(3L, "Retired")));

        mvc.perform(get("/visit-modes").with(admin()).param("active", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].modeId").value(3));
    }

    @Test
    void getReturnsRow() throws Exception {
        when(service.fetchOne(1L)).thenReturn(mode(1L, "Walk in"));

        mvc.perform(get("/visit-modes/1").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Walk in"));
    }

    @Test
    void getMissingRowIs404ProblemDetail() throws Exception {
        mvc.perform(get("/visit-modes/42").with(admin()))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("No record with id 42"));
    }

    @Test
    void createReturns201WithLocation() throws Exception {
        when(service.create(any(VisitModes.class))).thenReturn(mode(51L, "Phone call"));

        mvc.perform(post("/visit-modes").with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Phone call\",\"isactive\":true}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/visit-modes/51")))
                .andExpect(jsonPath("$.modeId").value(51));
    }

    @Test
    void createRejectsInvalidBody() throws Exception {
        String tooLong = "x".repeat(151); // VisitModes.name is @Size(max = 150)

        mvc.perform(post("/visit-modes").with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + tooLong + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.name").value("size must be between 0 and 150"));
        verifyNoInteractions(service);
    }

    @Test
    void replaceReturnsUpdatedRow() throws Exception {
        when(service.replace(eq(1L), any(VisitModes.class))).thenReturn(Optional.of(mode(1L, "Walk-in")));

        mvc.perform(put("/visit-modes/1").with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Walk-in\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Walk-in"));
        verify(service).replace(eq(1L), any(VisitModes.class));
    }

    @Test
    void replaceMissingRowIs404() throws Exception {
        when(service.replace(eq(42L), any(VisitModes.class))).thenReturn(Optional.empty());

        mvc.perform(put("/visit-modes/42").with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Ghost\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteReturns204() throws Exception {
        when(service.delete(1L)).thenReturn(true);

        mvc.perform(delete("/visit-modes/1").with(admin()))
                .andExpect(status().isNoContent());
        verify(service).delete(1L);
    }

    @Test
    void deleteMissingOrAlreadyDeletedRowIs404() throws Exception {
        when(service.delete(42L)).thenReturn(false);

        mvc.perform(delete("/visit-modes/42").with(admin()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("No record with id 42"));
    }

    private static VisitModes mode(Long id, String name) {
        VisitModes mode = new VisitModes(id);
        mode.setName(name);
        return mode;
    }
}
