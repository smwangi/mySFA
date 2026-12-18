package com.samwan.mysfa.integrations.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.samwan.mysfa.integrations.application.IntegrationsProperties;
import com.samwan.mysfa.integrations.application.WebhookSender;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class HttpWebhookSenderTest {

    @Test
    void preservesStatusWhenBodyIsTruncatedOrStalls() throws IOException {
        var settings = new IntegrationsProperties.Webhooks(
                0, null, null, 0, null, Duration.ofSeconds(1), false, false, null, null);
        var sender = new HttpWebhookSender(new IntegrationsProperties(null, settings));
        var release = new CountDownLatch(1);
        HttpServer receiver = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        receiver.createContext("/truncated", exchange -> {
            exchange.sendResponseHeaders(410, 10);
            exchange.close();
        });
        receiver.createContext("/stall", exchange -> {
            exchange.sendResponseHeaders(200, 10);
            try {
                release.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                exchange.close();
            }
        });
        receiver.start();
        try {
            URI base = URI.create("http://127.0.0.1:" + receiver.getAddress().getPort());
            WebhookSender.Result truncated = sender.post(base.resolve("/truncated"), Map.of(), "{}");
            assertThat(truncated.statusCode()).isEqualTo(410);
            assertThat(truncated.response()).isNull();

            WebhookSender.Result stalled = sender.post(base.resolve("/stall"), Map.of(), "{}");
            assertThat(stalled.succeeded()).isTrue();
            assertThat(stalled.response()).isNull();
            assertThat(stalled.durationMs()).isLessThan(3000);
        } finally {
            release.countDown();
            receiver.stop(0);
        }
    }
}
