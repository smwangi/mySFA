package com.samwan.mysfa.reference.api;

import com.samwan.mysfa.reference.application.ReferenceItemService;
import com.samwan.mysfa.reference.domain.ProductCategory;
import com.samwan.mysfa.shared.api.MergePatcher;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/product-categories")
@Tag(name = "Product categories", description = "Groupings of catalog products.")
public class ProductCategoryController extends ReferenceItemController<ProductCategory> {

    public ProductCategoryController(ReferenceItemService<ProductCategory> service, MergePatcher patcher) {
        super(service, patcher);
    }

    @Override
    protected ProductCategory newItem(UUID id, CreateReferenceItemRequest request) {
        return new ProductCategory(id, request.code(), request.name(), request.description(), request.isActive());
    }
}
