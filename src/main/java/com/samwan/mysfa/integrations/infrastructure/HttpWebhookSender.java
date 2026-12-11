package com.samwan.mysfa.integrations.infrastructure;

import com.samwan.mysfa.integrations.application.IntegrationsProperties;
import com.samwan.mysfa.integrations.application.WebhookSender;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Posts deliveries with the JDK HTTP client: no redirects, bounded time, only the start of the answer is read. */
@Component
class HttpWebhookSender implements WebhookSender {

    private static final int RESPONSE_BYTES = 1000;

    private final HttpClient client;
    private final Duration responseTimeout;

    HttpWebhookSender(IntegrationsProperties properties) {
        this.client = HttpClient.newBuilder()
                .connectTimeout(properties.webhooks().connectTimeout())
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        this.responseTimeout = properties.webhooks().responseTimeout();
    }

    @Override
    public Result post(URI url, Map<String, String> headers, String body) {
        HttpRequest.Builder request = HttpRequest.newBuilder(url)
                .timeout(responseTimeout)
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        headers.forEach(request::header);
        long start = System.nanoTime();
        try {
            HttpResponse<InputStream> response = client.send(request.build(), HttpResponse.BodyHandlers.ofInputStream());
            String text;
            try (InputStream in = response.body()) {
                text = new String(in.readNBytes(RESPONSE_BYTES), StandardCharsets.UTF_8);
            }
            return new Result(response.statusCode(), text.isEmpty() ? null : text, millisSince(start));
        } catch (IOException e) {
            return new Result(null, e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage()),
                    millisSince(start));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Result(null, "Interrupted", millisSince(start));
        }
    }

    private static long millisSince(long start) {
        return Duration.ofNanos(System.nanoTime() - start).toMillis();
    }
}
