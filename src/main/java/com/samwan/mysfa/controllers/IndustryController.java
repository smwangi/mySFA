package com.samwan.mysfa.controllers;

import com.samwan.mysfa.model.Industries;
import com.samwan.mysfa.services.IndustryService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/industries")
public class IndustryController extends CrudController<Industries> {

    public IndustryController(IndustryService service) {
        super(service);
    }
}
