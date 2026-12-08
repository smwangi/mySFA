package com.samwan.mysfa.shared.api;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import java.util.Set;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.exc.UnrecognizedPropertyException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Applies a JSON Merge Patch to a resource's editable representation (ADR 0005).
 *
 * <p>A controller passes the current state as an "update document" record that holds only the
 * fields clients may change. The patch is merged into it, the result is read back with the
 * application's {@link JsonMapper} (so unknown properties, including read-only ones such as
 * {@code code}, are rejected), and then validated like a request body.
 */
@Component
public class MergePatcher {

    private final JsonMapper json;
    private final Validator validator;

    public MergePatcher(JsonMapper json, Validator validator) {
        this.json = json;
        this.validator = validator;
    }

    /**
     * @return the patched, validated document
     * @throws ApiException 400 {@code malformed-request} if the patch is not an object or does not fit the document
     * @throws ConstraintViolationException 400 {@code validation-failed} if the result breaks a constraint
     */
    public <T> T apply(T current, JsonNode patch, Class<T> type) {
        if (patch == null || !patch.isObject()) {
            throw new ApiException(ProblemType.MALFORMED_REQUEST, "A merge patch must be a JSON object.");
        }
        JsonNode merged = JsonMergePatch.apply(json.valueToTree(current), patch);
        T result;
        try {
            result = json.treeToValue(merged, type);
        } catch (UnrecognizedPropertyException e) {
            throw new ApiException(ProblemType.MALFORMED_REQUEST,
                    "Property '" + e.getPropertyName() + "' does not exist or cannot be changed.");
        } catch (JacksonException e) {
            throw new ApiException(ProblemType.MALFORMED_REQUEST, "The patch does not fit this resource.");
        }
        Set<ConstraintViolation<T>> violations = validator.validate(result);
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException(violations);
        }
        return result;
    }
}
