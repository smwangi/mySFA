package com.samwan.mysfa.catalog.application;

import com.samwan.mysfa.catalog.ProductCatalog;
import com.samwan.mysfa.catalog.domain.Product;
import com.samwan.mysfa.catalog.domain.ProductRepository;
import com.samwan.mysfa.identity.StaffDirectory;
import com.samwan.mysfa.reference.ReferenceList;
import com.samwan.mysfa.reference.ReferenceLookup;
import com.samwan.mysfa.shared.domain.AlreadyExistsException;
import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import com.samwan.mysfa.shared.domain.Money;
import com.samwan.mysfa.shared.domain.NotFoundException;
import com.samwan.mysfa.shared.domain.UuidV7;
import com.samwan.mysfa.shared.persistence.Pages;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Products (ADR 0012); also implements the module's published {@link ProductCatalog}. */
@Service
@Transactional
public class ProductService implements ProductCatalog {

    public record ProductDetails(String sku, String name, String description, UUID categoryId, UUID managerId,
            UUID ownerId, LocalDate launchDate, Money listPrice, boolean active) {}

    /** List filters; null fields do not restrict. {@code name} matches any part, ignoring case. */
    public record ProductFilter(String name, String sku, UUID categoryId, UUID managerId, UUID ownerId, Boolean active) {}

    private final ProductRepository products;
    private final ReferenceLookup references;
    private final StaffDirectory directory;

    ProductService(ProductRepository products, ReferenceLookup references, StaffDirectory directory) {
        this.products = products;
        this.references = references;
        this.directory = directory;
    }

    @Transactional(readOnly = true)
    public List<Product> list(ProductFilter f, UUID after, int limit) {
        return Pages.after(products, Pages.allOf(
                Pages.containsIgnoringCase("name", f.name()),
                Pages.equal("sku", f.sku()),
                Pages.equal("categoryId", f.categoryId()),
                Pages.equal("managerId", f.managerId()),
                Pages.equal("ownerId", f.ownerId()),
                Pages.equal("active", f.active())), after, limit);
    }

    @Transactional(readOnly = true)
    public Product get(UUID id) {
        return products.findById(id).orElseThrow(() -> new NotFoundException("Product", id));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ProductSummary> find(UUID productId) {
        return products.findById(productId).map(p -> new ProductSummary(p.getId(), p.name(), p.isActive(), p.listPrice()));
    }

    public Product create(ProductDetails details) {
        Product product = new Product(UuidV7.next(), details.name());
        apply(product, details, true);
        return products.save(product);
    }

    public Product update(UUID id, Function<Product, ProductDetails> edit) {
        Product product = get(id);
        apply(product, edit.apply(product), false);
        return product;
    }

    /** Deleting is for mistakes; retire a product that was sold with {@code active = false}. */
    public void delete(UUID id, Consumer<Product> precondition) {
        Product product = get(id);
        precondition.accept(product);
        products.delete(product);
    }

    private void apply(Product product, ProductDetails d, boolean isNew) {
        String sku = d.sku() == null || d.sku().isBlank() ? null : d.sku().strip();
        if (sku != null && !sku.equals(product.sku()) && products.existsBySku(sku)) {
            throw new AlreadyExistsException("A product with SKU " + sku + " already exists.");
        }
        references.requireUsable(ReferenceList.PRODUCT_CATEGORIES, d.categoryId(), isNew ? null : product.categoryId(), "product category");
        requireActiveUser(d.managerId(), isNew ? null : product.managerId(), "manager");
        requireActiveUser(d.ownerId(), isNew ? null : product.ownerId(), "owner");

        product.identify(sku);
        product.rename(d.name());
        product.describe(d.description());
        product.categorize(d.categoryId());
        product.assignResponsibility(d.managerId(), d.ownerId());
        product.scheduleLaunch(d.launchDate());
        product.price(d.listPrice());
        product.setActive(d.active());
    }

    /** A newly named product manager or owner must be an active user. */
    private void requireActiveUser(UUID userId, UUID currentId, String role) {
        if (userId != null && !Objects.equals(userId, currentId) && !directory.isActiveUser(userId)) {
            throw new BusinessRuleViolation("unknown-" + role, "The product " + role + " must be an active user.");
        }
    }
}
