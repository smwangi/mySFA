package com.samwan.mysfa.reference.api;

import com.samwan.mysfa.reference.application.ReferenceItemService;
import com.samwan.mysfa.reference.domain.Industry;
import com.samwan.mysfa.shared.api.MergePatcher;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/industries")
@Tag(name = "Industries", description = "Industries accounts operate in.")
public class IndustryController extends ReferenceItemController<Industry> {

    public IndustryController(ReferenceItemService<Industry> service, MergePatcher patcher) {
        super(service, patcher);
    }

    @Override
    protected Industry newItem(UUID id, CreateReferenceItemRequest request) {
        return new Industry(id, request.code(), request.name(), request.description(), request.isActive());
    }
}
