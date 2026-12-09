package com.samwan.mysfa.assistant.api;

import com.samwan.mysfa.assistant.application.AssistantService;
import com.samwan.mysfa.assistant.application.AssistantService.Action;
import com.samwan.mysfa.assistant.application.AssistantService.Decision;
import com.samwan.mysfa.assistant.application.AssistantService.Entry;
import com.samwan.mysfa.assistant.application.AssistantService.Turn;
import com.samwan.mysfa.assistant.domain.Conversation;
import com.samwan.mysfa.shared.api.CursorPage;
import com.samwan.mysfa.shared.api.PageQuery;
import com.samwan.mysfa.shared.api.ProblemType;
import io.github.bucket4j.ConsumptionProbe;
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
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClientException;

/**
 * The assistant (ADR 0016). Conversations belong to the user who started them. A reply may
 * propose actions that change data; they run only after {@code POST .../decisions}.
 */
@RestController
@RequestMapping("/api/v1/assistant/conversations")
@Tag(name = "Assistant", description = "Ask about your accounts, pipeline and visits, and have visits scheduled or logged.")
public class AssistantController {

    private static final Logger logger = LoggerFactory.getLogger(AssistantController.class);

    /** @param question at most 2,000 characters: bounds prompt size and model cost per call */
    public record AskRequest(@NotBlank @Size(max = 2000) String question) {}

    public record DecisionRequest(@NotBlank String actionId, @NotNull Boolean allow,
            @Schema(description = "Why you declined; passed to the assistant") @Size(max = 500) String reason) {}

    public record DecisionsRequest(@NotEmpty @Size(max = 20) List<@Valid DecisionRequest> decisions) {}

    public record ConversationResponse(UUID id, String title, boolean awaitingDecision, int messageCount,
            Instant createdAt, Instant updatedAt) {

        static ConversationResponse of(Conversation c) {
            return new ConversationResponse(c.getId(), c.title(), c.awaitingDecision(), c.messageCount(), c.createdAt(),
                    c.updatedAt());
        }
    }

    /**
     * @param answer  the assistant's reply; may be empty when it only proposes actions
     * @param actions the tools it used or wants to use this turn; those {@code AWAITING_CONFIRMATION}
     *                need a decision
     */
    public record TurnResponse(ConversationResponse conversation, String answer, List<Action> actions) {

        static TurnResponse of(Turn t) {
            return new TurnResponse(ConversationResponse.of(t.conversation()), t.answer(), t.actions());
        }
    }

    public record ConversationDetails(ConversationResponse conversation, List<Entry> entries) {}

    private final AssistantService assistant;
    private final AskRateLimiter rateLimiter;

    AssistantController(AssistantService assistant, AskRateLimiter rateLimiter) {
        this.assistant = assistant;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping
    @Operation(summary = "Start a conversation", description = "Asks the first question.")
    public ResponseEntity<TurnResponse> start(@AuthenticationPrincipal Jwt caller, @Valid @RequestBody AskRequest request) {
        limit(caller);
        Turn turn = assistant.start(request.question());
        return ResponseEntity.created(URI.create("/api/v1/assistant/conversations/" + turn.conversation().getId()))
                .body(TurnResponse.of(turn));
    }

    @PostMapping("/{id}/messages")
    @Operation(summary = "Ask a follow-up question", description = "422 (actions-awaiting-decision) while proposed actions wait for a decision.")
    public TurnResponse send(@AuthenticationPrincipal Jwt caller, @PathVariable UUID id, @Valid @RequestBody AskRequest request) {
        limit(caller);
        return TurnResponse.of(assistant.send(id, request.question()));
    }

    @PostMapping("/{id}/decisions")
    @Operation(summary = "Allow or decline proposed actions", description = "Decide every action awaiting confirmation; the assistant then continues.")
    public TurnResponse decide(@AuthenticationPrincipal Jwt caller, @PathVariable UUID id,
            @Valid @RequestBody DecisionsRequest request) {
        limit(caller);
        return TurnResponse.of(assistant.decide(id, request.decisions().stream()
                .map(d -> new Decision(d.actionId(), d.allow(), d.reason())).toList()));
    }

    @GetMapping
    @Operation(summary = "List your conversations", description = "Oldest first.")
    public CursorPage<ConversationResponse> list(@RequestParam(required = false) Integer limit,
            @RequestParam(required = false) String cursor) {
        PageQuery page = PageQuery.of(limit, cursor);
        return CursorPage.of(assistant.list(page.after(), page.fetchSize()), page, Conversation::getId, ConversationResponse::of);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a conversation with its questions, answers and actions")
    public ConversationDetails get(@PathVariable UUID id) {
        return new ConversationDetails(ConversationResponse.of(assistant.get(id)), assistant.entries(id));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a conversation")
    public void delete(@PathVariable UUID id) {
        assistant.delete(id);
    }

    private void limit(Jwt caller) {
        ConsumptionProbe probe = rateLimiter.tryConsume(caller.getSubject());
        if (!probe.isConsumed()) {
            throw new RateLimitExceededException(TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill()) + 1);
        }
    }

    /** The model backend (Ollama) is down or returned an error. */
    @ExceptionHandler(RestClientException.class)
    public ProblemDetail modelUnavailable(RestClientException e) {
        logger.warn("AI model call failed: {}", e.getMessage());
        return ProblemType.SERVICE_UNAVAILABLE.problem("The AI model is not available right now.");
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<ProblemDetail> rateLimited(RateLimitExceededException e) {
        ProblemDetail problem = ProblemType.RATE_LIMITED.problem(
                "Too many assistant requests. Try again in " + e.retryAfterSeconds() + " seconds.");
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, Long.toString(e.retryAfterSeconds()))
                .body(problem);
    }

    static final class RateLimitExceededException extends RuntimeException {

        private final long retryAfterSeconds;

        RateLimitExceededException(long retryAfterSeconds) {
            super(null, null, false, false);
            this.retryAfterSeconds = retryAfterSeconds;
        }

        long retryAfterSeconds() {
            return retryAfterSeconds;
        }
    }
}
