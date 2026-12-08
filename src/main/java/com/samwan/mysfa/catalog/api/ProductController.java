package com.samwan.mysfa.catalog.api;

import static com.samwan.mysfa.catalog.domain.Product.DESCRIPTION_MAX;
import static com.samwan.mysfa.catalog.domain.Product.NAME_MAX;
import static com.samwan.mysfa.catalog.domain.Product.SKU_MAX;
import static com.samwan.mysfa.catalog.domain.Product.SKU_PATTERN;

import com.samwan.mysfa.catalog.application.ProductService;
import com.samwan.mysfa.catalog.application.ProductService.ProductDetails;
import com.samwan.mysfa.catalog.application.ProductService.ProductFilter;
import com.samwan.mysfa.catalog.domain.Product;
import com.samwan.mysfa.shared.api.CursorPage;
import com.samwan.mysfa.shared.api.ETags;
import com.samwan.mysfa.shared.api.JsonMergePatch;
import com.samwan.mysfa.shared.api.MergePatcher;
import com.samwan.mysfa.shared.api.MoneyDto;
import com.samwan.mysfa.shared.api.PageQuery;
import com.samwan.mysfa.shared.api.Responses;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/** The product catalog. Everyone reads it; ADMIN or CATALOG_MANAGE maintains it. */
@RestController
@RequestMapping("/api/v1/products")
@Tag(name = "Products", description = "The product catalog. Changes need ADMIN or CATALOG_MANAGE.")
public class ProductController {

    public record ProductResponse(UUID id, String sku, String name, String description, UUID categoryId,
            @Schema(description = "Product manager (a user)") UUID managerId,
            @Schema(description = "Product owner (a user)") UUID ownerId,
            LocalDate launchDate, MoneyDto listPrice, boolean active, Instant createdAt, Instant updatedAt) {

        static ProductResponse of(Product p) {
            return new ProductResponse(p.getId(), p.sku(), p.name(), p.description(), p.categoryId(), p.managerId(),
                    p.ownerId(), p.launchDate(), MoneyDto.of(p.listPrice()), p.isActive(), p.createdAt(), p.updatedAt());
        }
    }

    public record CreateProductRequest(
            @Schema(description = "Unique code in other systems", example = "SFA-PRO") @Size(max = SKU_MAX) @Pattern(regexp = SKU_PATTERN) String sku,
            @NotBlank @Size(max = NAME_MAX) String name,
            @Size(max = DESCRIPTION_MAX) String description,
            UUID categoryId, UUID managerId, UUID ownerId,
            @Schema(example = "2027-01-15") LocalDate launchDate,
            @Valid MoneyDto listPrice,
            @Schema(description = "Defaults to true") Boolean active) {

        ProductDetails details() {
            return new ProductDetails(sku, name, description, categoryId, managerId, ownerId, launchDate,
                    MoneyDto.toDomain(listPrice), active == null || active);
        }
    }

    /** The editable fields of a product: the document a {@code PATCH} merges into. */
    public record ProductDocument(
            @Size(max = SKU_MAX) @Pattern(regexp = SKU_PATTERN) String sku,
            @NotBlank @Size(max = NAME_MAX) String name,
            @Size(max = DESCRIPTION_MAX) String description,
            UUID categoryId, UUID managerId, UUID ownerId,
            LocalDate launchDate,
            @Valid MoneyDto listPrice,
            @NotNull Boolean active) {

        static ProductDocument of(Product p) {
            return new ProductDocument(p.sku(), p.name(), p.description(), p.categoryId(), p.managerId(), p.ownerId(),
                    p.launchDate(), MoneyDto.of(p.listPrice()), p.isActive());
        }

        ProductDetails details() {
            return new ProductDetails(sku, name, description, categoryId, managerId, ownerId, launchDate,
                    MoneyDto.toDomain(listPrice), active);
        }
    }

    private final ProductService products;
    private final MergePatcher patcher;

    public ProductController(ProductService products, MergePatcher patcher) {
        this.products = products;
        this.patcher = patcher;
    }

    @GetMapping
    @Operation(summary = "List products")
    public CursorPage<ProductResponse> list(
            @Parameter(description = "Matches any part of the name, ignoring case") @RequestParam(required = false) String name,
            @RequestParam(required = false) String sku,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) UUID managerId,
            @RequestParam(required = false) UUID ownerId,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) String cursor) {
        PageQuery page = PageQuery.of(limit, cursor);
        ProductFilter filter = new ProductFilter(name, sku, categoryId, managerId, ownerId, active);
        return CursorPage.of(products.list(filter, page.after(), page.fetchSize()), page, Product::getId, ProductResponse::of);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a product")
    public ResponseEntity<ProductResponse> get(@PathVariable UUID id) {
        return Responses.ok(products.get(id), ProductResponse::of);
    }

    @PostMapping
    @Operation(summary = "Create a product")
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody CreateProductRequest request) {
        return Responses.created(products.create(request.details()), ProductResponse::of);
    }

    @PatchMapping(path = "/{id}", consumes = JsonMergePatch.MEDIA_TYPE)
    @Operation(summary = "Change a product", description = "JSON Merge Patch with If-Match. Set active to false to retire it.")
    public ResponseEntity<ProductResponse> update(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody JsonNode patch) {
        Product product = products.update(id, current -> {
            ETags.requireMatch(ifMatch, current.version());
            return patcher.apply(ProductDocument.of(current), patch, ProductDocument.class).details();
        });
        return Responses.ok(product, ProductResponse::of);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a product", description = "For mistakes; retire sold products instead. Requires If-Match.")
    public ResponseEntity<Void> delete(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        products.delete(id, current -> ETags.requireMatch(ifMatch, current.version()));
        return ResponseEntity.noContent().build();
    }
}
