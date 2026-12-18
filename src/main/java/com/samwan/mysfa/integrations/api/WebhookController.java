package com.samwan.mysfa.integrations.api;

import static com.samwan.mysfa.integrations.domain.WebhookSubscription.DESCRIPTION_MAX;
import static com.samwan.mysfa.integrations.domain.WebhookSubscription.URL_MAX;

import com.samwan.mysfa.integrations.application.WebhookService;
import com.samwan.mysfa.integrations.application.WebhookService.DeliveryFilter;
import com.samwan.mysfa.integrations.application.WebhookService.SubscriptionDetails;
import com.samwan.mysfa.integrations.application.WebhookService.WithSecret;
import com.samwan.mysfa.integrations.domain.DeliveryStatus;
import com.samwan.mysfa.integrations.domain.WebhookDelivery;
import com.samwan.mysfa.integrations.domain.WebhookDeliveryAttempt;
import com.samwan.mysfa.integrations.domain.WebhookEventType;
import com.samwan.mysfa.integrations.domain.WebhookSubscription;
import com.samwan.mysfa.shared.api.CursorPage;
import com.samwan.mysfa.shared.api.ETags;
import com.samwan.mysfa.shared.api.JsonMergePatch;
import com.samwan.mysfa.shared.api.MergePatcher;
import com.samwan.mysfa.shared.api.PageQuery;
import com.samwan.mysfa.shared.api.Responses;
import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.time.Instant;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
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
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tools.jackson.databind.JsonNode;

/** Outbound webhooks and their delivery log (ADR 0017). */
@RestController
@RequestMapping("/api/v1/webhooks")
@Tag(name = "Webhooks", description = """
        Signed HTTP callbacks about business events (Standard Webhooks). An integration client \
        manages its own webhooks; ADMIN and INTEGRATIONS_MANAGE manage every client's.""")
public class WebhookController {

    public record WebhookResponse(UUID id, UUID integrationClientId, String url, String description, List<String> events,
            boolean active, String disabledReason, Instant previousSecretExpiresAt, Instant createdAt, String createdBy,
            Instant updatedAt) {

        static WebhookResponse of(WebhookSubscription s) {
            return new WebhookResponse(s.getId(), s.integrationClientId(), s.url(), s.description(), wireNames(s.events()),
                    s.isActive(), s.disabledReason(), s.previousSecretExpiresAt(), s.createdAt(), s.createdBy(),
                    s.updatedAt());
        }
    }

    /** Returned when a secret is created: store it, it is not shown again. */
    public record WebhookWithSecretResponse(WebhookResponse webhook,
            @Schema(description = "whsec_..., for verifying webhook-signature. Shown only once.") String secret) {

        static WebhookWithSecretResponse of(WithSecret w) {
            return new WebhookWithSecretResponse(WebhookResponse.of(w.subscription()), w.secret());
        }
    }

    public record CreateWebhookRequest(
            @Schema(description = "The client the webhook belongs to. Administrators must give it; a client may leave it out.")
            UUID integrationClientId,
            @Schema(description = "https URL that receives a POST per event") @NotBlank @Size(max = URL_MAX) String url,
            @Size(max = DESCRIPTION_MAX) String description,
            @Schema(description = "Event types, e.g. account.created; see GET /api/v1/webhooks/event-types")
            @NotEmpty List<@NotBlank String> events,
            @Schema(description = "Defaults to true") Boolean active) {
    }

    /** The editable fields of a webhook; its owner is fixed. */
    public record WebhookDocument(
            @NotBlank @Size(max = URL_MAX) String url,
            @Size(max = DESCRIPTION_MAX) String description,
            @NotEmpty List<@NotBlank String> events,
            @NotNull Boolean active) {

        static WebhookDocument of(WebhookSubscription s) {
            return new WebhookDocument(s.url(), s.description(), wireNames(s.events()), s.isActive());
        }

        SubscriptionDetails details() {
            return new SubscriptionDetails(url, description, eventTypes(events), active);
        }
    }

    public record EventTypeResponse(String type, String description) {}

    public record DeliverySummary(UUID id, UUID eventId, String eventType, DeliveryStatus status, int attempts,
            Instant nextAttemptAt, Instant deliveredAt, String lastError, Instant createdAt) {

        static DeliverySummary of(WebhookDelivery d) {
            return new DeliverySummary(d.getId(), d.eventId(), d.eventType(), d.status(), d.attempts(), d.nextAttemptAt(),
                    d.deliveredAt(), d.lastError(), d.createdAt());
        }
    }

    public record AttemptResponse(Instant attemptedAt, boolean succeeded, Integer statusCode, int durationMs, String response) {

        static AttemptResponse of(WebhookDeliveryAttempt a) {
            return new AttemptResponse(a.attemptedAt(), a.succeeded(), a.statusCode(), a.durationMs(), a.response());
        }
    }

    /** A delivery in full: what was sent and every attempt. */
    public record DeliveryResponse(DeliverySummary summary, String payload, List<AttemptResponse> attempts) {}

    private final WebhookService webhooks;
    private final MergePatcher patcher;

    WebhookController(WebhookService webhooks, MergePatcher patcher) {
        this.webhooks = webhooks;
        this.patcher = patcher;
    }

    @GetMapping("/event-types")
    @Operation(summary = "List the event types webhooks can subscribe to")
    public List<EventTypeResponse> eventTypes() {
        return Arrays.stream(WebhookEventType.values()).filter(WebhookEventType::isSubscribable)
                .map(t -> new EventTypeResponse(t.wireName(), t.description())).toList();
    }

    @GetMapping
    @Operation(summary = "List webhooks", description = "A client sees its own; administrators can filter by integrationClientId.")
    public CursorPage<WebhookResponse> list(
            @RequestParam(required = false) UUID integrationClientId,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) String cursor) {
        PageQuery page = PageQuery.of(limit, cursor);
        return CursorPage.of(webhooks.list(integrationClientId, page.after(), page.fetchSize()), page,
                WebhookSubscription::getId, WebhookResponse::of);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a webhook")
    public ResponseEntity<WebhookResponse> get(@PathVariable UUID id) {
        return Responses.ok(webhooks.get(id), WebhookResponse::of);
    }

    @PostMapping
    @Operation(summary = "Create a webhook", description = """
            Returns the signing secret once. 422 webhook-url-not-allowed for non-https or internal \
            addresses, unknown-event-type for an event that does not exist.""")
    public ResponseEntity<WebhookWithSecretResponse> create(@Valid @RequestBody CreateWebhookRequest request) {
        WithSecret created = webhooks.create(request.integrationClientId(), new SubscriptionDetails(request.url(),
                request.description(), eventTypes(request.events()), request.active() == null || request.active()));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(created.subscription().getId()).toUri();
        return ResponseEntity.created(location).eTag(ETags.of(created.subscription().version()))
                .body(WebhookWithSecretResponse.of(created));
    }

    @PatchMapping(path = "/{id}", consumes = JsonMergePatch.MEDIA_TYPE)
    @Operation(summary = "Change a webhook", description = """
            JSON Merge Patch with If-Match. events is replaced as a whole. Setting active to true \
            switches it back on after mySFA switched it off (410 Gone).""")
    public ResponseEntity<WebhookResponse> update(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody JsonNode patch) {
        WebhookSubscription subscription = webhooks.update(id, current -> {
            ETags.requireMatch(ifMatch, current.version());
            return patcher.apply(WebhookDocument.of(current), patch, WebhookDocument.class).details();
        });
        return Responses.ok(subscription, WebhookResponse::of);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a webhook", description = "Deletes its deliveries too. Requires If-Match.")
    public ResponseEntity<Void> delete(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        webhooks.delete(id, current -> ETags.requireMatch(ifMatch, current.version()));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/secret-rotations")
    @Operation(summary = "Rotate the signing secret", description = """
            Returns the new secret once. Deliveries carry signatures from both secrets until \
            previousSecretExpiresAt, so the receiver can switch without rejecting anything. Requires If-Match.""")
    public ResponseEntity<WebhookWithSecretResponse> rotateSecret(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        WithSecret rotated = webhooks.rotateSecret(id, current -> ETags.requireMatch(ifMatch, current.version()));
        return ResponseEntity.ok().eTag(ETags.of(rotated.subscription().version())).body(WebhookWithSecretResponse.of(rotated));
    }

    @PostMapping("/{id}/pings")
    @Operation(summary = "Send a test delivery", description = "Queues a webhook.ping delivery (202). Follow it in the delivery log.")
    public ResponseEntity<DeliverySummary> ping(@PathVariable UUID id) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(DeliverySummary.of(webhooks.ping(id)));
    }

    @GetMapping("/{id}/deliveries")
    @Operation(summary = "List a webhook's deliveries", description = "Oldest first. Filter by status to find failures.")
    public CursorPage<DeliverySummary> deliveries(
            @PathVariable UUID id,
            @RequestParam(required = false) DeliveryStatus status,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) String cursor) {
        PageQuery page = PageQuery.of(limit, cursor);
        return CursorPage.of(webhooks.deliveries(id, new DeliveryFilter(status, eventType), page.after(), page.fetchSize()),
                page, WebhookDelivery::getId, DeliverySummary::of);
    }

    @GetMapping("/{id}/deliveries/{deliveryId}")
    @Operation(summary = "Get a delivery, its payload and every attempt")
    public DeliveryResponse delivery(@PathVariable UUID id, @PathVariable UUID deliveryId) {
        return response(id, webhooks.delivery(id, deliveryId));
    }

    @PostMapping("/{id}/deliveries/{deliveryId}/redeliveries")
    @Operation(summary = "Send a delivery again", description = """
            Queues a delivered or failed delivery again now, with the same webhook-id and a fresh set \
            of retries. 422 delivery-pending while it is still being sent.""")
    public DeliveryResponse redeliver(@PathVariable UUID id, @PathVariable UUID deliveryId) {
        return response(id, webhooks.redeliver(id, deliveryId));
    }

    private DeliveryResponse response(UUID id, WebhookDelivery d) {
        return new DeliveryResponse(DeliverySummary.of(d), d.payload(),
                webhooks.attempts(id, d.getId()).stream().map(AttemptResponse::of).toList());
    }

    private static List<String> wireNames(Set<WebhookEventType> types) {
        return types.stream().map(WebhookEventType::wireName).sorted().toList();
    }

    private static Set<WebhookEventType> eventTypes(List<String> names) {
        Set<WebhookEventType> types = EnumSet.noneOf(WebhookEventType.class);
        for (String name : names) {
            types.add(WebhookEventType.fromWireName(name.strip()).filter(WebhookEventType::isSubscribable)
                    .orElseThrow(() -> new BusinessRuleViolation("unknown-event-type",
                            "Unknown event type " + name + "; see GET /api/v1/webhooks/event-types.")));
        }
        return types;
    }
}
