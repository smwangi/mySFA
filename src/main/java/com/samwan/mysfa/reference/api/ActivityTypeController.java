package com.samwan.mysfa.reference.api;

import com.samwan.mysfa.reference.application.ReferenceItemService;
import com.samwan.mysfa.reference.domain.ActivityType;
import com.samwan.mysfa.shared.api.MergePatcher;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/activity-types")
@Tag(name = "Activity types", description = "Kinds of sales activity: call, meeting, demo, ...")
public class ActivityTypeController extends ReferenceItemController<ActivityType> {

    public ActivityTypeController(ReferenceItemService<ActivityType> service, MergePatcher patcher) {
        super(service, patcher);
    }

    @Override
    protected ActivityType newItem(UUID id, CreateReferenceItemRequest request) {
        return new ActivityType(id, request.code(), request.name(), request.description(), request.isActive());
    }
}
