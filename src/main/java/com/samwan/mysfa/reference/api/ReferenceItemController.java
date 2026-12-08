package com.samwan.mysfa.reference.api;

import com.samwan.mysfa.reference.application.ReferenceItemService;
import com.samwan.mysfa.reference.domain.ReferenceItem;
import com.samwan.mysfa.shared.api.CursorPage;
import com.samwan.mysfa.shared.api.ETags;
import com.samwan.mysfa.shared.api.JsonMergePatch;
import com.samwan.mysfa.shared.api.MergePatcher;
import com.samwan.mysfa.shared.api.PageQuery;
import com.samwan.mysfa.shared.api.Responses;
import com.samwan.mysfa.shared.domain.UuidV7;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.RequestParam;
import tools.jackson.databind.JsonNode;

/**
 * The endpoints of a simple reference list (ADR 0009). Each list has its own small subclass that
 * supplies the path, the OpenAPI tag and how to create an item; the request and response shapes
 * are the same for all of them.
 *
 * <pre>
 * GET    /api/v1/{list}?active=&amp;limit=&amp;cursor=   page of items, in creation order
 * GET    /api/v1/{list}/{id}                     one item, with ETag
 * POST   /api/v1/{list}                          create; 201 with Location and ETag
 * PATCH  /api/v1/{list}/{id}   If-Match          JSON Merge Patch of name, description, active
 * DELETE /api/v1/{list}/{id}   If-Match          soft delete; 204
 * </pre>
 */
public abstract class ReferenceItemController<T extends ReferenceItem> {

    private final ReferenceItemService<T> service;
    private final MergePatcher patcher;

    protected ReferenceItemController(ReferenceItemService<T> service, MergePatcher patcher) {
        this.service = service;
        this.patcher = patcher;
    }

    /** Creates the list's entity from a validated request. */
    protected abstract T newItem(UUID id, CreateReferenceItemRequest request);

    @GetMapping
    @Operation(summary = "List items", description = "Items in creation order, one page at a time.")
    public CursorPage<ReferenceItemResponse> list(
            @Parameter(description = "true: only active items; false: only retired ones") @RequestParam(required = false) Boolean active,
            @Parameter(description = "Page size, 1 to 100 (default 50)") @RequestParam(required = false) Integer limit,
            @Parameter(description = "nextCursor from the previous page") @RequestParam(required = false) String cursor) {
        PageQuery page = PageQuery.of(limit, cursor);
        return CursorPage.of(service.list(active, page.after(), page.fetchSize()), page,
                ReferenceItem::getId, ReferenceItemResponse::of);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get an item")
    public ResponseEntity<ReferenceItemResponse> get(@PathVariable UUID id) {
        return Responses.ok(service.get(id), ReferenceItemResponse::of);
    }

    @PostMapping
    @Operation(summary = "Create an item", description = "Requires ADMIN. The code must be unique in the list.")
    public ResponseEntity<ReferenceItemResponse> create(@Valid @RequestBody CreateReferenceItemRequest request) {
        return Responses.created(service.create(newItem(UuidV7.next(), request)), ReferenceItemResponse::of);
    }

    @PatchMapping(path = "/{id}", consumes = JsonMergePatch.MEDIA_TYPE)
    @Operation(summary = "Change an item", description = "Requires ADMIN and If-Match. JSON Merge Patch of name, description and active.")
    public ResponseEntity<ReferenceItemResponse> update(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody JsonNode patch) {
        T item = service.update(id, current -> {
            ETags.requireMatch(ifMatch, current.version());
            patcher.apply(ReferenceItemUpdate.of(current), patch, ReferenceItemUpdate.class).applyTo(current);
        });
        return Responses.ok(item, ReferenceItemResponse::of);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete an item", description = "Requires ADMIN and If-Match. To stop offering a value, set active to false instead.")
    public ResponseEntity<Void> delete(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        service.delete(id, current -> ETags.requireMatch(ifMatch, current.version()));
        return ResponseEntity.noContent().build();
    }
}
