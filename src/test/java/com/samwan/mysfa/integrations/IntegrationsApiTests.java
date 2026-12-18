package com.samwan.mysfa.integrations;

import static com.samwan.mysfa.shared.security.TestJwts.admin;
import static com.samwan.mysfa.shared.security.TestJwts.rep;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.samwan.mysfa.TestcontainersConfiguration;
import com.samwan.mysfa.integrations.application.WebhookDispatcher;
import com.samwan.mysfa.integrations.domain.WebhookEventType;
import com.samwan.mysfa.integrations.domain.WebhookOutbox;
import com.samwan.mysfa.shared.api.JsonMergePatch;
import com.samwan.mysfa.shared.security.ApiAuthoritiesConverter;
import com.samwan.mysfa.shared.security.Roles;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Base64;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.authentication.DisabledException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Machine clients and webhooks (ADR 0017), delivering to a real HTTP receiver on this machine.
 * Development settings let deliveries go to http://127.0.0.1.
 */
@SpringBootTest(properties = {
        "mysfa.integrations.webhooks.allow-http=true",
        "mysfa.integrations.webhooks.allow-private-networks=true"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class IntegrationsApiTests {

    record Received(String path, Map<String, String> headers, String body) {}

    static HttpServer receiver;
    static final List<Received> received = new CopyOnWriteArrayList<>();
    /** Status codes to answer, per path; 204 when none is queued. */
    static final Map<String, Deque<Integer>> answers = new ConcurrentHashMap<>();

    @BeforeAll
    static void startReceiver() throws IOException {
        receiver = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        receiver.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            Map<String, String> headers = new java.util.HashMap<>();
            exchange.getRequestHeaders().forEach((name, values) -> headers.put(name.toLowerCase(), values.getFirst()));
            received.add(new Received(path, headers, new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
            Deque<Integer> queued = answers.get(path);
            Integer status = queued == null ? null : queued.poll();
            byte[] answer = "tha\0nks".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status == null ? 200 : status, answer.length);
            exchange.getResponseBody().write(answer);
            exchange.close();
        });
        receiver.start();
    }

    @AfterAll
    static void stopReceiver() {
        receiver.stop(0);
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ApiAuthoritiesConverter authorities;

    @Autowired
    WebhookDispatcher dispatcher;

    @BeforeEach
    void drain() {
        dispatcher.dispatchDue();
        received.clear();
        answers.clear();
    }

    @Test
    void onlyRegisteredActiveClientsAreLetIn() throws Exception {
        String clientId = "erp-" + UUID.randomUUID();
        RequestPostProcessor erp = machine(clientId);
        assertRefused(clientId, "not registered");

        String client = register(clientId, "Acme ERP");
        mvc.perform(get(client).with(admin()))
                .andExpect(jsonPath("$.clientId").value(clientId))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.lastSeenAt").value(nullValue()));
        mvc.perform(get("/api/v1/accounts").with(erp)).andExpect(status().isOk());
        mvc.perform(get(client).with(admin())).andExpect(jsonPath("$.lastSeenAt").value(notNullValue()));

        mvc.perform(post("/api/v1/integration-clients").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clientId\":\"" + clientId + "\",\"name\":\"Again\"}"))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/v1/integration-clients").with(admin()).param("name", "acme"))
                .andExpect(jsonPath("$.items[*].clientId", hasItem(clientId)));

        patch(admin(), client, "{\"active\":false}").andExpect(status().isOk());
        assertRefused(clientId, "deactivated");
        patch(admin(), client, "{\"active\":true}").andExpect(status().isOk());
        mvc.perform(get("/api/v1/accounts").with(erp)).andExpect(status().isOk());

        // People are not affected; onboarding is for administrators.
        mvc.perform(get("/api/v1/integration-clients").with(rep())).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/integration-clients").with(erp)).andExpect(status().isForbidden());
        assertThatThrownBy(() -> mvc.perform(get("/api/v1/accounts").with(machineWithoutClientId())))
                .isInstanceOf(DisabledException.class);

        String etag = mvc.perform(get(client).with(admin())).andReturn().getResponse().getHeader(HttpHeaders.ETAG);
        mvc.perform(delete(client).with(admin()).header(HttpHeaders.IF_MATCH, etag)).andExpect(status().isNoContent());
        assertRefused(clientId, "not registered");
    }

    @Test
    void selectedSubscriptionsStayLockedUntilCommit(
            @Autowired WebhookOutbox outbox, @Autowired TransactionTemplate tx) throws Exception {
        String client = register("locked-" + UUID.randomUUID(), "Locked");
        String webhook = createWebhook(admin(), client, "/hooks/" + UUID.randomUUID(), "account.deleted");
        UUID id = UUID.fromString(idOf(webhook));
        var other = new TransactionTemplate(tx.getTransactionManager());
        other.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        String lock = "select id from webhook_subscriptions where id = ? for update skip locked";
        tx.executeWithoutResult(status -> {
            assertThat(outbox.subscribersTo(WebhookEventType.ACCOUNT_DELETED)).contains(id);
            other.executeWithoutResult(ignored ->
                    assertThat(jdbc.sql(lock).param(id).query(UUID.class).list()).isEmpty());
        });
        assertThat(jdbc.sql(lock).param(id).query(UUID.class).list()).containsExactly(id);
    }

    @Test
    void subscribedEventsAreDeliveredSignedAndLogged() throws Exception {
        String clientId = "crm-" + UUID.randomUUID();
        register(clientId, "Sync");
        RequestPostProcessor crm = machine(clientId);
        String path = "/hooks/" + UUID.randomUUID();

        mvc.perform(get("/api/v1/webhooks/event-types").with(crm))
                .andExpect(jsonPath("$[*].type", hasItem("opportunity.won")))
                .andExpect(jsonPath("$[*].type", not(hasItem("webhook.ping"))));
        String created = mvc.perform(post("/api/v1/webhooks").with(crm).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"" + url(path)
                                + "\",\"events\":[\"account.created\",\"account.deleted\",\"account.reassigned\"]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.webhook.events", contains("account.created", "account.deleted", "account.reassigned")))
                .andExpect(jsonPath("$.webhook.active").value(true))
                .andExpect(jsonPath("$.secret", startsWith("whsec_")))
                .andReturn().getResponse().getContentAsString();
        String webhook = "/api/v1/webhooks/" + JsonPath.read(created, "$.webhook.id");
        String secret = JsonPath.read(created, "$.secret");
        mvc.perform(get(webhook).with(crm)).andExpect(status().isOk()).andExpect(jsonPath("$.secret").doesNotExist());

        String account = JsonPath.read(mvc.perform(post("/api/v1/accounts").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Hooked Ltd\"}")).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");
        assertThat(received).isEmpty(); // queued with the change, sent by the dispatcher
        dispatcher.dispatchDue();

        Received delivery = only(path);
        assertThat(delivery.headers()).containsEntry("content-type", "application/json");
        assertThat(verify(secret, delivery)).isTrue();
        assertThat((String) JsonPath.read(delivery.body(), "$.type")).isEqualTo("account.created");
        assertThat((String) JsonPath.read(delivery.body(), "$.data.id")).isEqualTo(account);
        assertThat((String) JsonPath.read(delivery.body(), "$.data.href")).isEqualTo("/api/v1/accounts/" + account);

        String deliveryId = JsonPath.read(mvc.perform(get(webhook + "/deliveries").with(crm))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].status").value("DELIVERED"))
                .andExpect(jsonPath("$.items[0].eventType").value("account.created"))
                .andReturn().getResponse().getContentAsString(), "$.items[0].id");
        assertThat(delivery.headers()).containsEntry("webhook-id", deliveryId);
        mvc.perform(get(webhook + "/deliveries/" + deliveryId).with(crm))
                .andExpect(jsonPath("$.payload").value(delivery.body()))
                .andExpect(jsonPath("$.attempts[0].succeeded").value(true))
                .andExpect(jsonPath("$.attempts[0].statusCode").value(200))
                .andExpect(jsonPath("$.attempts[0].response").value("thanks"));

        // A redelivery has the same id, so receivers can tell it is a repeat.
        mvc.perform(post(webhook + "/deliveries/" + deliveryId + "/redeliveries").with(crm)).andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.status").value("PENDING"));
        received.clear();
        dispatcher.dispatchDue();
        assertThat(only(path).headers()).containsEntry("webhook-id", deliveryId);

        // Business events carry their own details.
        String owner = JsonPath.read(mvc.perform(get("/api/v1/me").with(person("owner-" + UUID.randomUUID())))
                .andReturn().getResponse().getContentAsString(), "$.profile.id");
        received.clear();
        patch(admin(), "/api/v1/accounts/" + account, "{\"ownerId\":\"" + owner + "\"}").andExpect(status().isOk());
        dispatcher.dispatchDue();
        Received reassigned = only(path);
        assertThat((String) JsonPath.read(reassigned.body(), "$.type")).isEqualTo("account.reassigned");
        assertThat((String) JsonPath.read(reassigned.body(), "$.data.newOwnerId")).isEqualTo(owner);

        received.clear();
        String live = mvc.perform(get("/api/v1/accounts/" + account).with(admin()))
                .andReturn().getResponse().getHeader(HttpHeaders.ETAG);
        mvc.perform(delete("/api/v1/accounts/" + account).with(admin()).header(HttpHeaders.IF_MATCH, live))
                .andExpect(status().isNoContent());
        dispatcher.dispatchDue();
        Received deleted = only(path);
        assertThat((String) JsonPath.read(deleted.body(), "$.type")).isEqualTo("account.deleted");
        Number version = JsonPath.read(deleted.body(), "$.data.version");
        assertThat(version.longValue()).isEqualTo(Long.parseLong(live.replace("\"", "")) + 1);

        // Other clients cannot see it; administrators can.
        String otherId = "other-" + UUID.randomUUID();
        register(otherId, "Other");
        mvc.perform(get(webhook).with(machine(otherId))).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/webhooks").with(machine(otherId))).andExpect(jsonPath("$.items", hasSize(0)));
        mvc.perform(get(webhook).with(admin())).andExpect(status().isOk());
        mvc.perform(get("/api/v1/webhooks").with(rep())).andExpect(status().isForbidden());
    }

    @Test
    void failuresAreRetriedAndGoneReceiversAreSwitchedOff() throws Exception {
        String clientId = "flaky-" + UUID.randomUUID();
        String client = register(clientId, "Flaky");
        String path = "/hooks/" + UUID.randomUUID();
        assertThat(createWebhook(admin(), client, path, "webhook.ping")).isEqualTo("422");
        mvc.perform(post("/api/v1/webhooks").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"integrationClientId\":\"" + idOf(client) + "\",\"url\":\"" + url(path) + "\",\"events\":[\"nope\"]}"))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.rule").value("unknown-event-type"));
        String webhook = createWebhook(admin(), client, path, "visit.completed");

        answers.put(path, new ArrayDeque<>(List.of(503, 410)));
        String delivery = JsonPath.read(mvc.perform(post(webhook + "/pings").with(admin())).andExpect(status().isAccepted())
                .andExpect(jsonPath("$.eventType").value("webhook.ping"))
                .andReturn().getResponse().getContentAsString(), "$.id");
        dispatcher.dispatchDue();
        mvc.perform(get(webhook + "/deliveries/" + delivery).with(admin()))
                .andExpect(jsonPath("$.summary.status").value("PENDING"))
                .andExpect(jsonPath("$.summary.lastError").value("HTTP 503"))
                .andExpect(jsonPath("$.summary.nextAttemptAt").value(notNullValue()));
        dispatcher.dispatchDue();
        assertThat(received).hasSize(1); // not due yet

        jdbc.sql("""
                update webhook_deliveries set next_attempt_at = now() - interval '1 second',
                    created_at = now() - interval '40 days' where id = ?::uuid
                """)
                .param(delivery).update();
        dispatcher.dispatchDue();
        dispatcher.purgeFinished();
        mvc.perform(get(webhook + "/deliveries/" + delivery).with(admin()))
                .andExpect(jsonPath("$.summary.status").value("FAILED"))
                .andExpect(jsonPath("$.attempts[*].statusCode", contains(503, 410)));
        mvc.perform(get(webhook).with(admin()))
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.disabledReason", startsWith("The receiver answered 410 Gone")));
        mvc.perform(post(webhook + "/pings").with(admin())).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.rule").value("webhook-inactive"));

        // Switched back on, a redelivery gets through.
        jdbc.sql("update webhook_deliveries set finished_at = now() - interval '31 days' where id = ?::uuid")
                .param(delivery).update();
        patch(admin(), webhook, "{\"active\":true}").andExpect(status().isOk())
                .andExpect(jsonPath("$.disabledReason").value(nullValue()));
        mvc.perform(post(webhook + "/deliveries/" + delivery + "/redeliveries").with(admin())).andExpect(status().isOk());
        dispatcher.purgeFinished();
        dispatcher.dispatchDue();
        dispatcher.purgeFinished();
        mvc.perform(get(webhook + "/deliveries/" + delivery).with(admin()))
                .andExpect(jsonPath("$.summary.status").value("DELIVERED"))
                .andExpect(jsonPath("$.summary.attempts").value(3));
        jdbc.sql("update webhook_deliveries set finished_at = now() - interval '31 days' where id = ?::uuid")
                .param(delivery).update();
        assertThat(dispatcher.purgeFinished()).isEqualTo(1);
    }

    @Test
    void rotatedSecretsOverlapAndDeactivatedClientsReceiveNothing() throws Exception {
        String clientId = "rotate-" + UUID.randomUUID();
        String client = register(clientId, "Rotating");
        String path = "/hooks/" + UUID.randomUUID();
        String created = mvc.perform(post("/api/v1/webhooks").with(machine(clientId)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"" + url(path) + "\",\"events\":[\"account.created\"]}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String webhook = "/api/v1/webhooks/" + JsonPath.read(created, "$.webhook.id");
        String oldSecret = JsonPath.read(created, "$.secret");

        String etag = mvc.perform(get(webhook).with(admin())).andReturn().getResponse().getHeader(HttpHeaders.ETAG);
        String rotated = mvc.perform(post(webhook + "/secret-rotations").with(machine(clientId)).header(HttpHeaders.IF_MATCH, etag))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.webhook.previousSecretExpiresAt").value(notNullValue()))
                .andReturn().getResponse().getContentAsString();
        String newSecret = JsonPath.read(rotated, "$.secret");
        assertThat(newSecret).isNotEqualTo(oldSecret);
        String current = mvc.perform(get(webhook).with(admin())).andReturn().getResponse().getHeader(HttpHeaders.ETAG);
        mvc.perform(post(webhook + "/secret-rotations").with(machine(clientId)).header(HttpHeaders.IF_MATCH, current))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.rule").value("secret-rotation-in-progress"));

        mvc.perform(post(webhook + "/pings").with(machine(clientId))).andExpect(status().isAccepted());
        dispatcher.dispatchDue();
        Received ping = only(path);
        assertThat(ping.headers().get("webhook-signature").split(" ")).hasSize(2);
        assertThat(verify(newSecret, ping)).isTrue();
        assertThat(verify(oldSecret, ping)).isTrue();

        // While its client is switched off, a webhook receives nothing new.
        patch(admin(), client, "{\"active\":false}").andExpect(status().isOk());
        received.clear();
        mvc.perform(post("/api/v1/accounts").with(admin()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Quiet Ltd\"}")).andExpect(status().isCreated());
        dispatcher.dispatchDue();
        assertThat(received).filteredOn(r -> r.path().equals(path)).isEmpty();
    }

    @Test
    void urlsMustBeHttpsAndPublicUnlessDevelopmentSettingsSayOtherwise() throws Exception {
        String client = register("urls-" + UUID.randomUUID(), "Urls");
        mvc.perform(post("/api/v1/webhooks").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"integrationClientId\":\"" + idOf(client) + "\",\"url\":\"https://u:p@example.com/x\",\"events\":[\"account.created\"]}"))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.rule").value("webhook-url-not-allowed"));
        mvc.perform(post("/api/v1/webhooks").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://example.com/x\",\"events\":[\"account.created\"]}"))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.rule").value("client-required"));
    }

    // --- helpers ---

    /**
     * The client is refused while it authenticates (401 in production; MockMvc runs the token
     * conversion in the test, so the refusal surfaces as the exception itself).
     */
    private void assertRefused(String clientId, String why) {
        assertThatThrownBy(() -> mvc.perform(get("/api/v1/accounts").with(machine(clientId))))
                .isInstanceOf(DisabledException.class).hasMessageContaining(why);
        RequestPostProcessor mixed = jwt().jwt(t -> t.claim("azp", clientId).claim("roles", "SALES_REP INTEGRATION"))
                .authorities(authorities);
        assertThatThrownBy(() -> mvc.perform(get("/api/v1/accounts").with(mixed)))
                .isInstanceOf(DisabledException.class).hasMessageContaining(why);
    }

    private RequestPostProcessor machine(String clientId) {
        return jwt().jwt(t -> t.subject("service-account-" + clientId).claim("azp", clientId)
                        .claim("roles", List.of(Roles.INTEGRATION)))
                .authorities(authorities);
    }

    private RequestPostProcessor machineWithoutClientId() {
        return jwt().jwt(t -> t.subject("anonymous-machine").claim("roles", List.of(Roles.INTEGRATION))).authorities(authorities);
    }

    private RequestPostProcessor person(String subject) {
        return com.samwan.mysfa.shared.security.TestJwts.person(authorities, subject, subject + "@example.com", Roles.SALES_REP);
    }

    private String register(String clientId, String name) throws Exception {
        return mvc.perform(post("/api/v1/integration-clients").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clientId\":\"" + clientId + "\",\"name\":\"" + name + "\",\"contactEmail\":\"Ops@Example.com\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contactEmail").value("ops@example.com"))
                .andReturn().getResponse().getHeader(HttpHeaders.LOCATION).replaceFirst("^https?://[^/]+", "");
    }

    private static String idOf(String path) {
        return path.substring(path.lastIndexOf('/') + 1);
    }

    /** @return the webhook's path, or the problem's status for a refused one */
    private String createWebhook(RequestPostProcessor caller, String clientPath, String path, String event) throws Exception {
        String clientId = idOf(clientPath);
        var result = mvc.perform(post("/api/v1/webhooks").with(caller).contentType(MediaType.APPLICATION_JSON)
                .content("{\"integrationClientId\":\"" + clientId + "\",\"url\":\"" + url(path) + "\",\"events\":[\"" + event + "\"]}"))
                .andReturn().getResponse();
        return result.getStatus() == 201 ? "/api/v1/webhooks/" + JsonPath.read(result.getContentAsString(), "$.webhook.id")
                : String.valueOf(result.getStatus());
    }

    private static String url(String path) {
        return "http://127.0.0.1:" + receiver.getAddress().getPort() + path;
    }

    private static Received only(String path) {
        List<Received> matching = received.stream().filter(r -> r.path().equals(path)).toList();
        assertThat(matching).hasSize(1);
        return matching.getFirst();
    }

    /** Checks a delivery's signature the way a receiver would (Standard Webhooks). */
    private static boolean verify(String secret, Received r) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(Base64.getDecoder().decode(secret.substring("whsec_".length())), "HmacSHA256"));
        String expected = "v1," + Base64.getEncoder().encodeToString(mac.doFinal(
                (r.headers().get("webhook-id") + "." + r.headers().get("webhook-timestamp") + "." + r.body())
                        .getBytes(StandardCharsets.UTF_8)));
        return List.of(r.headers().get("webhook-signature").split(" ")).contains(expected);
    }

    private ResultActions patch(RequestPostProcessor caller, String path, String body) throws Exception {
        String etag = mvc.perform(get(path).with(admin())).andReturn().getResponse().getHeader(HttpHeaders.ETAG);
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch(path).with(caller)
                .header(HttpHeaders.IF_MATCH, etag).contentType(JsonMergePatch.MEDIA_TYPE).content(body));
    }
}
