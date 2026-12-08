package com.samwan.mysfa.ai;

import io.github.bucket4j.ConsumptionProbe;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClientException;

@RestController
@RequestMapping("/ai")
public class AiController {

    private static final Logger logger = LoggerFactory.getLogger(AiController.class);

    /** @param question at most 2,000 characters: bounds prompt size and model cost per call */
    public record AskRequest(@NotBlank @Size(max = 2000) String question) {}

    public record AskResponse(String answer) {}

    private final SalesAssistant salesAssistant;
    private final AskRateLimiter rateLimiter;

    public AiController(SalesAssistant salesAssistant, AskRateLimiter rateLimiter) {
        this.salesAssistant = salesAssistant;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping("/ask")
    public AskResponse ask(@AuthenticationPrincipal Jwt caller, @Valid @RequestBody AskRequest request) {
        ConsumptionProbe probe = rateLimiter.tryConsume(caller.getSubject());
        if (!probe.isConsumed()) {
            throw new RateLimitExceededException(TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill()) + 1);
        }
        return new AskResponse(salesAssistant.ask(request.question()));
    }

    /** The model backend (Ollama) is down or returned an error. */
    @ExceptionHandler(RestClientException.class)
    public ProblemDetail modelUnavailable(RestClientException e) {
        logger.warn("AI model call failed: {}", e.getMessage());
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, "The AI model is not available right now.");
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<ProblemDetail> rateLimited(RateLimitExceededException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS,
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
