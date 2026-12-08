package com.samwan.mysfa.pipeline.api;

import static com.samwan.mysfa.pipeline.domain.Sale.DETAILS_MAX;

import com.samwan.mysfa.pipeline.application.SaleService;
import com.samwan.mysfa.pipeline.application.SaleService.SaleDetails;
import com.samwan.mysfa.pipeline.application.SaleService.SaleFilter;
import com.samwan.mysfa.pipeline.domain.Sale;
import com.samwan.mysfa.shared.api.CursorPage;
import com.samwan.mysfa.shared.api.ETags;
import com.samwan.mysfa.shared.api.JsonMergePatch;
import com.samwan.mysfa.shared.api.MergePatcher;
import com.samwan.mysfa.shared.api.MoneyDto;
import com.samwan.mysfa.shared.api.PageQuery;
import com.samwan.mysfa.shared.api.Responses;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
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

/** Sales: recorded when an opportunity is won, or entered directly. Visible like accounts, by seller. */
@RestController
@RequestMapping("/api/v1/sales")
@Tag(name = "Sales", description = "Completed sales, scoped to the caller's own or team's.")
public class SaleController {

    public record SaleResponse(UUID id, UUID accountId, UUID productId,
            @Schema(description = "The won opportunity it came from; null if entered directly") UUID opportunityId,
            UUID soldBy, LocalDate saleDate, MoneyDto amount, UUID countryId, String details, boolean active,
            Instant createdAt, Instant updatedAt) {

        static SaleResponse of(Sale s) {
            return new SaleResponse(s.getId(), s.accountId(), s.productId(), s.opportunityId(), s.soldBy(), s.saleDate(),
                    MoneyDto.of(s.amount()), s.countryId(), s.details(), s.isActive(), s.createdAt(), s.updatedAt());
        }
    }

    public record CreateSaleRequest(
            @NotNull UUID accountId,
            UUID productId,
            @Schema(description = "Defaults to the caller") UUID soldBy,
            @NotNull LocalDate saleDate,
            @NotNull @Valid MoneyDto amount,
            @Schema(description = "Defaults to the account's") UUID countryId,
            @Size(max = DETAILS_MAX) String details,
            @Schema(description = "Defaults to true") Boolean active) {

        SaleDetails toDetails() {
            return new SaleDetails(productId, soldBy, saleDate, MoneyDto.toDomain(amount), countryId, details, active == null || active);
        }
    }

    public record SaleDocument(UUID productId, UUID soldBy, @NotNull LocalDate saleDate, @NotNull @Valid MoneyDto amount,
            UUID countryId, @Size(max = DETAILS_MAX) String details, @NotNull Boolean active) {

        static SaleDocument of(Sale s) {
            return new SaleDocument(s.productId(), s.soldBy(), s.saleDate(), MoneyDto.of(s.amount()), s.countryId(), s.details(), s.isActive());
        }

        SaleDetails toDetails() {
            return new SaleDetails(productId, soldBy, saleDate, MoneyDto.toDomain(amount), countryId, details, active);
        }
    }

    private final SaleService sales;
    private final MergePatcher patcher;

    public SaleController(SaleService sales, MergePatcher patcher) {
        this.sales = sales;
        this.patcher = patcher;
    }

    @GetMapping
    @Operation(summary = "List sales")
    public CursorPage<SaleResponse> list(
            @RequestParam(required = false) UUID accountId,
            @RequestParam(required = false) UUID productId,
            @RequestParam(required = false) UUID soldBy,
            @RequestParam(required = false) UUID opportunityId,
            @Schema(description = "Sale date on or after") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Schema(description = "Sale date on or before") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) String cursor) {
        PageQuery page = PageQuery.of(limit, cursor);
        SaleFilter filter = new SaleFilter(accountId, productId, soldBy, opportunityId, from, to, active);
        return CursorPage.of(sales.list(filter, page.after(), page.fetchSize()), page, Sale::getId, SaleResponse::of);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a sale")
    public ResponseEntity<SaleResponse> get(@PathVariable UUID id) {
        return Responses.ok(sales.get(id), SaleResponse::of);
    }

    @PostMapping
    @Operation(summary = "Record a sale", description = "For sales made outside the pipeline; winning an opportunity records its sale itself.")
    public ResponseEntity<SaleResponse> create(@Valid @RequestBody CreateSaleRequest request) {
        return Responses.created(sales.create(request.accountId(), request.toDetails()), SaleResponse::of);
    }

    @PatchMapping(path = "/{id}", consumes = JsonMergePatch.MEDIA_TYPE)
    @Operation(summary = "Change a sale", description = "JSON Merge Patch with If-Match.")
    public ResponseEntity<SaleResponse> update(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody JsonNode patch) {
        Sale sale = sales.update(id, current -> {
            ETags.requireMatch(ifMatch, current.version());
            return patcher.apply(SaleDocument.of(current), patch, SaleDocument.class).toDetails();
        });
        return Responses.ok(sale, SaleResponse::of);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a sale", description = "Only sales entered directly; deactivate those from won deals. Requires If-Match.")
    public ResponseEntity<Void> delete(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        sales.delete(id, current -> ETags.requireMatch(ifMatch, current.version()));
        return ResponseEntity.noContent().build();
    }
}
