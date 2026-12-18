package com.samwan.mysfa.integrations.api;

import static com.samwan.mysfa.integrations.domain.IntegrationClient.CLIENT_ID_MAX;
import static com.samwan.mysfa.integrations.domain.IntegrationClient.DESCRIPTION_MAX;
import static com.samwan.mysfa.integrations.domain.IntegrationClient.EMAIL_MAX;
import static com.samwan.mysfa.integrations.domain.IntegrationClient.NAME_MAX;

import com.samwan.mysfa.integrations.application.IntegrationClientService;
import com.samwan.mysfa.integrations.application.IntegrationClientService.ClientDetails;
import com.samwan.mysfa.integrations.domain.IntegrationClient;
import com.samwan.mysfa.shared.api.CursorPage;
import com.samwan.mysfa.shared.api.ETags;
import com.samwan.mysfa.shared.api.JsonMergePatch;
import com.samwan.mysfa.shared.api.MergePatcher;
import com.samwan.mysfa.shared.api.PageQuery;
import com.samwan.mysfa.shared.api.Responses;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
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

/** The registry of machine clients (ADR 0017). */
@RestController
@RequestMapping("/api/v1/integration-clients")
@Tag(name = "Integration clients", description = """
        Third-party systems allowed to call the API. Create the client in the identity provider first \
        (client credentials, INTEGRATION role), then register its client id here: unregistered or \
        deactivated clients are refused (401). Requires ADMIN or INTEGRATIONS_MANAGE.""")
public class IntegrationClientController {

    public record ClientResponse(UUID id, String clientId, String name, String description, String contactEmail,
            boolean active, Instant lastSeenAt, Instant createdAt, String createdBy, Instant updatedAt) {

        static ClientResponse of(IntegrationClient c) {
            return new ClientResponse(c.getId(), c.clientId(), c.name(), c.description(), c.contactEmail(), c.isActive(),
                    c.lastSeenAt(), c.createdAt(), c.createdBy(), c.updatedAt());
        }
    }

    public record RegisterClientRequest(
            @Schema(description = "The client id in the identity provider (the token's client_id or azp claim)")
            @NotBlank @Size(max = CLIENT_ID_MAX) String clientId,
            @NotBlank @Size(max = NAME_MAX) String name,
            @Size(max = DESCRIPTION_MAX) String description,
            @Schema(description = "Who to contact about this integration") @Email @Size(max = EMAIL_MAX) String contactEmail,
            @Schema(description = "Defaults to true") Boolean active) {
    }

    /** The editable fields of a client; its client id is fixed. */
    public record ClientDocument(
            @NotBlank @Size(max = NAME_MAX) String name,
            @Size(max = DESCRIPTION_MAX) String description,
            @Email @Size(max = EMAIL_MAX) String contactEmail,
            @NotNull Boolean active) {

        static ClientDocument of(IntegrationClient c) {
            return new ClientDocument(c.name(), c.description(), c.contactEmail(), c.isActive());
        }

        ClientDetails details() {
            return new ClientDetails(name, description, contactEmail, active);
        }
    }

    private final IntegrationClientService clients;
    private final MergePatcher patcher;

    IntegrationClientController(IntegrationClientService clients, MergePatcher patcher) {
        this.clients = clients;
        this.patcher = patcher;
    }

    @GetMapping
    @Operation(summary = "List integration clients")
    public CursorPage<ClientResponse> list(
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) String cursor) {
        PageQuery page = PageQuery.of(limit, cursor);
        return CursorPage.of(clients.list(active, name, page.after(), page.fetchSize()), page, IntegrationClient::getId,
                ClientResponse::of);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get an integration client")
    public ResponseEntity<ClientResponse> get(@PathVariable UUID id) {
        return Responses.ok(clients.get(id), ClientResponse::of);
    }

    @PostMapping
    @Operation(summary = "Register an integration client", description = "409 if the client id is already registered.")
    public ResponseEntity<ClientResponse> register(@Valid @RequestBody RegisterClientRequest request) {
        IntegrationClient client = clients.register(request.clientId(), new ClientDetails(request.name(),
                request.description(), request.contactEmail(), request.active() == null || request.active()));
        return Responses.created(client, ClientResponse::of);
    }

    @PatchMapping(path = "/{id}", consumes = JsonMergePatch.MEDIA_TYPE)
    @Operation(summary = "Change an integration client",
            description = "JSON Merge Patch with If-Match. Setting active to false refuses the client from then on.")
    public ResponseEntity<ClientResponse> update(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody JsonNode patch) {
        IntegrationClient client = clients.update(id, current -> {
            ETags.requireMatch(ifMatch, current.version());
            return patcher.apply(ClientDocument.of(current), patch, ClientDocument.class).details();
        });
        return Responses.ok(client, ClientResponse::of);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Remove an integration client",
            description = "Deletes its webhooks and their deliveries too, and refuses the client from then on. Requires If-Match.")
    public ResponseEntity<Void> delete(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        clients.delete(id, current -> ETags.requireMatch(ifMatch, current.version()));
        return ResponseEntity.noContent().build();
    }
}
