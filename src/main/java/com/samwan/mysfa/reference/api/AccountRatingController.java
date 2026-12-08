package com.samwan.mysfa.reference.api;

import com.samwan.mysfa.reference.application.ReferenceItemService;
import com.samwan.mysfa.reference.domain.AccountRating;
import com.samwan.mysfa.shared.api.MergePatcher;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/account-ratings")
@Tag(name = "Account ratings", description = "How promising an account is: hot, warm, cold.")
public class AccountRatingController extends ReferenceItemController<AccountRating> {

    public AccountRatingController(ReferenceItemService<AccountRating> service, MergePatcher patcher) {
        super(service, patcher);
    }

    @Override
    protected AccountRating newItem(UUID id, CreateReferenceItemRequest request) {
        return new AccountRating(id, request.code(), request.name(), request.description(), request.isActive());
    }
}
