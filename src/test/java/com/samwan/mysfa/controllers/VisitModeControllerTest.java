package com.samwan.mysfa.controllers;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.samwan.mysfa.model.VisitModes;
import com.samwan.mysfa.services.VisitModeService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(VisitModeController.class)
class VisitModeControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    VisitModeService visitModeService;

    @Test
    void listsActiveVisitModesByDefault() throws Exception {
        VisitModes walkIn = new VisitModes(1L);
        walkIn.setName("Walk in");
        VisitModes impromptu = new VisitModes(2L);
        impromptu.setName("Impromptu");
        when(visitModeService.fetchAll(true)).thenReturn(List.of(walkIn, impromptu));

        mvc.perform(get("/visit-mode"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Walk in"))
                .andExpect(jsonPath("$[1].modeId").value(2));
    }

    @Test
    void listsInactiveVisitModesWhenAsked() throws Exception {
        when(visitModeService.fetchAll(false)).thenReturn(List.of());

        mvc.perform(get("/visit-mode").param("active", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
}
