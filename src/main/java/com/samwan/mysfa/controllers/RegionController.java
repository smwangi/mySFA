package com.samwan.mysfa.controllers;

import com.samwan.mysfa.model.Regions;
import com.samwan.mysfa.services.RegionService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/regions")
public class RegionController extends CrudController<Regions> {

    public RegionController(RegionService service) {
        super(service);
    }
}
