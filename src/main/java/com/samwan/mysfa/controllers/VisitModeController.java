package com.samwan.mysfa.controllers;

import com.samwan.mysfa.model.VisitModes;
import com.samwan.mysfa.services.VisitModeService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/visit-mode")
public class VisitModeController extends BaseController {

    private final VisitModeService visitModeService;

    public VisitModeController(VisitModeService visitModeService) {
        this.visitModeService = visitModeService;
    }

    @GetMapping
    public List<VisitModes> listVisitModes(@RequestParam(defaultValue = "true") boolean active) {
        return visitModeService.fetchAll(active);
    }
}
