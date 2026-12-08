package com.samwan.mysfa.reference.api;

import com.samwan.mysfa.reference.application.ReferenceItemService;
import com.samwan.mysfa.reference.domain.AccountType;
import com.samwan.mysfa.shared.api.MergePatcher;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/account-types")
@Tag(name = "Account types", description = "What kind of relationship an account is: customer, prospect, partner, ...")
public class AccountTypeController extends ReferenceItemController<AccountType> {

    public AccountTypeController(ReferenceItemService<AccountType> service, MergePatcher patcher) {
        super(service, patcher);
    }

    @Override
    protected AccountType newItem(UUID id, CreateReferenceItemRequest request) {
        return new AccountType(id, request.code(), request.name(), request.description(), request.isActive());
    }
}
