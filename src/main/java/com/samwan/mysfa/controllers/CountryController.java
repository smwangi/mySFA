package com.samwan.mysfa.controllers;

import com.samwan.mysfa.model.Countries;
import com.samwan.mysfa.services.CountryService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/countries")
public class CountryController extends CrudController<Countries> {

    public CountryController(CountryService service) {
        super(service);
    }
}
