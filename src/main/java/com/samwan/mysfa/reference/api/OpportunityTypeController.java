package com.samwan.mysfa.reference.api;

import com.samwan.mysfa.reference.application.ReferenceItemService;
import com.samwan.mysfa.reference.domain.OpportunityType;
import com.samwan.mysfa.shared.api.MergePatcher;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/opportunity-types")
@Tag(name = "Opportunity types", description = "Kinds of deal: new business, renewal, ...")
public class OpportunityTypeController extends ReferenceItemController<OpportunityType> {

    public OpportunityTypeController(ReferenceItemService<OpportunityType> service, MergePatcher patcher) {
        super(service, patcher);
    }

    @Override
    protected OpportunityType newItem(UUID id, CreateReferenceItemRequest request) {
        return new OpportunityType(id, request.code(), request.name(), request.description(), request.isActive());
    }
}
