package com.samwan.mysfa.reference.api;

import com.samwan.mysfa.reference.application.ReferenceItemService;
import com.samwan.mysfa.reference.domain.VisitMode;
import com.samwan.mysfa.shared.api.MergePatcher;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/visit-modes")
@Tag(name = "Visit modes", description = "How customer visits happen: in person, video call, ...")
public class VisitModeController extends ReferenceItemController<VisitMode> {

    public VisitModeController(ReferenceItemService<VisitMode> service, MergePatcher patcher) {
        super(service, patcher);
    }

    @Override
    protected VisitMode newItem(UUID id, CreateReferenceItemRequest request) {
        return new VisitMode(id, request.code(), request.name(), request.description(), request.isActive());
    }
}
