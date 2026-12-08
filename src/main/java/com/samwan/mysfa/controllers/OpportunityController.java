package com.samwan.mysfa.controllers;

import com.samwan.mysfa.model.Opportunities;
import com.samwan.mysfa.services.OpportunityService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/opportunities")
public class OpportunityController extends CrudController<Opportunities> {

    public OpportunityController(OpportunityService service) {
        super(service);
    }
}
