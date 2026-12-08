package com.samwan.mysfa.controllers;

import com.samwan.mysfa.model.SystemMenus;
import com.samwan.mysfa.services.SystemMenuService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/system-menus")
public class SystemMenuController extends CrudController<SystemMenus> {

    public SystemMenuController(SystemMenuService service) {
        super(service);
    }
}
