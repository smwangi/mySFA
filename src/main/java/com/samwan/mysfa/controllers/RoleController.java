package com.samwan.mysfa.controllers;

import com.samwan.mysfa.model.Usergroups;
import com.samwan.mysfa.services.RoleService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/roles")
public class RoleController extends CrudController<Usergroups> {

    public RoleController(RoleService service) {
        super(service);
    }
}
