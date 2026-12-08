package com.samwan.mysfa.controllers;

import com.samwan.mysfa.model.AccountTypes;
import com.samwan.mysfa.services.AccountTypeService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/account-types")
public class AccountTypeController extends CrudController<AccountTypes> {

    public AccountTypeController(AccountTypeService service) {
        super(service);
    }
}
