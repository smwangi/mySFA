package com.samwan.mysfa.controllers;

import com.samwan.mysfa.model.SystemModules;
import com.samwan.mysfa.services.SystemModuleService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/system-modules")
public class SystemModuleController extends CrudController<SystemModules> {

    public SystemModuleController(SystemModuleService service) {
        super(service);
    }
}
