package com.samwan.mysfa.integrations.application;

import java.net.URI;
import java.util.Map;

/** Posts a delivery to a receiver. Implementations must not follow redirects. */
public interface WebhookSender {

    /**
     * @param statusCode the receiver's HTTP status; null if it could not be reached
     * @param response   the start of its answer, or the network error
     */
    record Result(Integer statusCode, String response, long durationMs) {

        public boolean succeeded() {
            return statusCode != null && statusCode >= 200 && statusCode < 300;
        }
    }

    /** Never throws for network failures: they come back as a result without a status. */
    Result post(URI url, Map<String, String> headers, String body);
}
