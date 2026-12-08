package com.samwan.mysfa.ai;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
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

    public record AskRequest(@NotBlank String question) {}

    public record AskResponse(String answer) {}

    private final SalesAssistant salesAssistant;

    public AiController(SalesAssistant salesAssistant) {
        this.salesAssistant = salesAssistant;
    }

    @PostMapping("/ask")
    public AskResponse ask(@Valid @RequestBody AskRequest request) {
        return new AskResponse(salesAssistant.ask(request.question()));
    }

    /** The model backend (Ollama) is down or returned an error. */
    @ExceptionHandler(RestClientException.class)
    public ProblemDetail modelUnavailable(RestClientException e) {
        logger.warn("AI model call failed: {}", e.getMessage());
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, "The AI model is not available right now.");
    }
}
