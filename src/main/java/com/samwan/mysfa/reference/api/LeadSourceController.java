package com.samwan.mysfa.reference.api;

import com.samwan.mysfa.reference.application.ReferenceItemService;
import com.samwan.mysfa.reference.domain.LeadSource;
import com.samwan.mysfa.shared.api.MergePatcher;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/lead-sources")
@Tag(name = "Lead sources", description = "Where opportunities come from.")
public class LeadSourceController extends ReferenceItemController<LeadSource> {

    public LeadSourceController(ReferenceItemService<LeadSource> service, MergePatcher patcher) {
        super(service, patcher);
    }

    @Override
    protected LeadSource newItem(UUID id, CreateReferenceItemRequest request) {
        return new LeadSource(id, request.code(), request.name(), request.description(), request.isActive());
    }
}
