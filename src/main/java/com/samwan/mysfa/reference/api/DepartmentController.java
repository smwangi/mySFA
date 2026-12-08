package com.samwan.mysfa.reference.api;

import com.samwan.mysfa.reference.application.ReferenceItemService;
import com.samwan.mysfa.reference.domain.Department;
import com.samwan.mysfa.shared.api.MergePatcher;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/departments")
@Tag(name = "Departments", description = "Internal departments that staff belong to.")
public class DepartmentController extends ReferenceItemController<Department> {

    public DepartmentController(ReferenceItemService<Department> service, MergePatcher patcher) {
        super(service, patcher);
    }

    @Override
    protected Department newItem(UUID id, CreateReferenceItemRequest request) {
        return new Department(id, request.code(), request.name(), request.description(), request.isActive());
    }
}
