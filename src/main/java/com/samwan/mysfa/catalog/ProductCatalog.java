package com.samwan.mysfa.catalog;

import com.samwan.mysfa.shared.domain.Money;
import java.util.Optional;
import java.util.UUID;

/** The catalog module's published API: what other modules (e.g. the pipeline) may know about a product. */
public interface ProductCatalog {

    /** The product, or empty if it does not exist or was deleted. */
    Optional<ProductSummary> find(UUID productId);

    /** @param listPrice null when the product has no list price */
    record ProductSummary(UUID id, String name, boolean active, Money listPrice) {}
}
