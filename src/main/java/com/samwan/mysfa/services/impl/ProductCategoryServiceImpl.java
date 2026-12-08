package com.samwan.mysfa.services.impl;

import com.samwan.mysfa.model.Categories;
import com.samwan.mysfa.repository.ProductCategoryRepository;
import com.samwan.mysfa.services.ProductCategoryService;
import org.springframework.stereotype.Service;

@Service
public class ProductCategoryServiceImpl extends AbstractBaseService<Categories, ProductCategoryRepository> implements ProductCategoryService {

    public ProductCategoryServiceImpl(ProductCategoryRepository repository) {
        super(repository);
    }
}
