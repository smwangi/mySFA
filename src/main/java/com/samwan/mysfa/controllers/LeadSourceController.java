package com.samwan.mysfa.controllers;

import com.samwan.mysfa.model.OpportunitySources;
import com.samwan.mysfa.services.LeadSourceService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/lead-sources")
public class LeadSourceController extends CrudController<OpportunitySources> {

    public LeadSourceController(LeadSourceService service) {
        super(service);
    }
}
