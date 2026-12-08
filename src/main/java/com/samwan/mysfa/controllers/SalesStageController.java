package com.samwan.mysfa.controllers;

import com.samwan.mysfa.model.Salestages;
import com.samwan.mysfa.services.SalesStageService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/sales-stages")
public class SalesStageController extends CrudController<Salestages> {

    public SalesStageController(SalesStageService service) {
        super(service);
    }
}
