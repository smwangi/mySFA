package com.samwan.mysfa.controllers;

import com.samwan.mysfa.model.Categories;
import com.samwan.mysfa.services.ProductCategoryService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/product-categories")
public class ProductCategoryController extends CrudController<Categories> {

    public ProductCategoryController(ProductCategoryService service) {
        super(service);
    }
}
