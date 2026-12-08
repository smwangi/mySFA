package com.samwan.mysfa.reference.api;

import com.samwan.mysfa.reference.application.ReferenceItemService;
import com.samwan.mysfa.reference.domain.ContactType;
import com.samwan.mysfa.shared.api.MergePatcher;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/contact-types")
@Tag(name = "Contact types", description = "The role a contact plays at an account.")
public class ContactTypeController extends ReferenceItemController<ContactType> {

    public ContactTypeController(ReferenceItemService<ContactType> service, MergePatcher patcher) {
        super(service, patcher);
    }

    @Override
    protected ContactType newItem(UUID id, CreateReferenceItemRequest request) {
        return new ContactType(id, request.code(), request.name(), request.description(), request.isActive());
    }
}
