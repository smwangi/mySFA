package com.samwan.mysfa.controllers;

import com.samwan.mysfa.model.VisitModes;
import com.samwan.mysfa.services.VisitModeService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/visit-modes")
public class VisitModeController extends CrudController<VisitModes> {

    public VisitModeController(VisitModeService service) {
        super(service);
    }
}
