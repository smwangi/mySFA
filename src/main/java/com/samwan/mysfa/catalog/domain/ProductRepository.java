package com.samwan.mysfa.catalog.domain;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;

public interface ProductRepository extends Repository<Product, UUID>, JpaSpecificationExecutor<Product> {

    Optional<Product> findById(UUID id);

    boolean existsBySku(String sku);

    Product save(Product product);

    void delete(Product product);
}
