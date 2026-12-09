package com.samwan.mysfa.audit;

import static com.samwan.mysfa.shared.security.TestJwts.admin;
import static com.samwan.mysfa.shared.security.TestJwts.manager;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.samwan.mysfa.TestcontainersConfiguration;
import com.samwan.mysfa.shared.api.JsonMergePatch;
import com.samwan.mysfa.shared.security.ApiAuthoritiesConverter;
import com.samwan.mysfa.shared.security.Roles;
import com.samwan.mysfa.shared.security.TestJwts;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** The audit log (ADR 0015): every change, who made it, from where, in which transaction. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AuditApiTests {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ApiAuthoritiesConverter authorities;

    @Test
    void everyChangeIsRecordedWithWhoAndWhere() throws Exception {
        Person rep = person(Roles.SALES_REP);
        Person boss = person(Roles.SALES_MANAGER);
        String account = JsonPath.read(mvc.perform(post("/api/v1/accounts").with(rep.jwt()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Audited Ltd\"}")).andExpect(status().isCreated()).andReturn().getResponse()
                .getContentAsString(), "$.id");
        String path = "/api/v1/accounts/" + account;
        patch(rep.jwt(), path, "{\"name\":\"Audited Holdings\"}").andExpect(status().isOk());
        patch(admin(), path, "{\"ownerId\":\"" + boss.id() + "\"}").andExpect(status().isOk());
        mvc.perform(delete(path).with(admin()).header(HttpHeaders.IF_MATCH, etag(path))).andExpect(status().isNoContent());

        String body = mvc.perform(get("/api/v1/audit-events").with(admin()).param("subjectId", account).param("order", "OLDEST"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].action").value(contains("CREATED", "UPDATED", "ACCOUNT_REASSIGNED", "UPDATED", "DELETED")))
                .andExpect(jsonPath("$.items[*].subjectType").value(everyItem(is("Account"))))
                .andExpect(jsonPath("$.items[0].actor").value(rep.subject()))
                .andExpect(jsonPath("$.items[0].actorId").value(rep.id()))
                .andExpect(jsonPath("$.items[0].clientIp").value("127.0.0.1"))
                .andExpect(jsonPath("$.items[0].subjectVersion").value(0))
                .andExpect(jsonPath("$.items[0].summary").value("Account created"))
                .andExpect(jsonPath("$.items[1].subjectVersion").value(1))
                .andExpect(jsonPath("$.items[2].actor").value("admin-1"))
                .andExpect(jsonPath("$.items[2].details.previousOwnerId").value(rep.id()))
                .andExpect(jsonPath("$.items[2].details.newOwnerId").value(boss.id()))
                .andReturn().getResponse().getContentAsString();
        List<Number> transactions = JsonPath.read(body, "$.items[*].transactionId");
        assertThat(transactions.get(0)).isNotEqualTo(transactions.get(1));
        assertThat(transactions.get(2)).isEqualTo(transactions.get(3));

        mvc.perform(get("/api/v1/audit-events").with(admin()).param("subjectId", account).param("actorId", rep.id()))
                .andExpect(jsonPath("$.items[*].action").value(contains("UPDATED", "CREATED")));
        mvc.perform(get("/api/v1/audit-events").with(admin()).param("subjectType", "Account").param("action", "DELETED")
                        .param("limit", "1"))
                .andExpect(jsonPath("$.items[0].subjectId").value(account));
    }

    @Test
    void aRejectedChangeLeavesNoEntry() throws Exception {
        Person rep = person(Roles.SALES_REP);
        String account = JsonPath.read(mvc.perform(post("/api/v1/accounts").with(rep.jwt()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Steady Ltd\"}")).andExpect(status().isCreated()).andReturn().getResponse()
                .getContentAsString(), "$.id");
        mvc.perform(post("/api/v1/visits").with(rep.jwt()).contentType(MediaType.APPLICATION_JSON).content("{\"accountId\":\""
                + account + "\",\"reason\":\"Backwards\",\"scheduledStart\":\"2026-12-10T10:00:00Z\",\"scheduledEnd\":\"2026-12-10T09:00:00Z\"}"))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(get("/api/v1/audit-events").with(admin()).param("actorId", rep.id()))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].subjectId").value(account));
        // Profiles are provisioned at first sign-in, before the request is authenticated: by the system.
        mvc.perform(get("/api/v1/audit-events").with(admin()).param("subjectId", rep.id()).param("order", "OLDEST"))
                .andExpect(jsonPath("$.items[0].action").value("CREATED"))
                .andExpect(jsonPath("$.items[0].subjectType").value("User"))
                .andExpect(jsonPath("$.items[0].actor").value("system"));
    }

    @Test
    void theLogIsAppendOnlyAndForAuditorsOnly() throws Exception {
        mvc.perform(get("/api/v1/audit-events").with(manager())).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/audit-events").with(TestJwts.rep())).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/audit-events")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/audit-events").with(admin()).param("actorId", UUID.randomUUID().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(0)));

        person(Roles.SALES_REP);
        assertThatThrownBy(() -> jdbc.sql("update audit_events set actor = 'someone-else'").update())
                .hasMessageContaining("append-only");
        assertThatThrownBy(() -> jdbc.sql("delete from audit_events").update()).hasMessageContaining("append-only");
    }

    record Person(String subject, String id, RequestPostProcessor jwt) {}

    private Person person(String role) throws Exception {
        String subject = UUID.randomUUID().toString();
        RequestPostProcessor jwt = TestJwts.person(authorities, subject, "a-" + subject.substring(0, 8) + "@example.com", role);
        String id = JsonPath.read(mvc.perform(get("/api/v1/me").with(jwt)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.profile.id");
        return new Person(subject, id, jwt);
    }

    private String etag(String path) throws Exception {
        return mvc.perform(get(path).with(admin())).andReturn().getResponse().getHeader(HttpHeaders.ETAG);
    }

    private ResultActions patch(RequestPostProcessor caller, String path, String body) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch(path).with(caller)
                .header(HttpHeaders.IF_MATCH, etag(path)).contentType(JsonMergePatch.MEDIA_TYPE).content(body));
    }
}
