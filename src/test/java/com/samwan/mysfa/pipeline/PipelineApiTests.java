package com.samwan.mysfa.pipeline;

import static com.samwan.mysfa.shared.security.TestJwts.admin;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.samwan.mysfa.TestcontainersConfiguration;
import com.samwan.mysfa.shared.api.JsonMergePatch;
import com.samwan.mysfa.shared.security.ApiAuthoritiesConverter;
import com.samwan.mysfa.shared.security.Roles;
import com.samwan.mysfa.shared.security.TestJwts;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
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

/** Opportunities, sales and targets end to end (ADR 0013), with a manager, their rep and an outsider. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PipelineApiTests {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ApiAuthoritiesConverter authorities;

    Person manager;
    Person rep;
    Person outsider;
    String account;

    @BeforeEach
    void team() throws Exception {
        manager = person(Roles.SALES_MANAGER);
        rep = person(Roles.SALES_REP);
        outsider = person(Roles.SALES_REP);
        patch(admin(), "/api/v1/users/" + rep.id(), "{\"managerId\":\"" + manager.id() + "\"}").andExpect(status().isOk());
        account = id(mvc.perform(post("/api/v1/accounts").with(rep.jwt()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Pipeline Ltd\",\"countryId\":\"" + ref("countries", "KE") + "\",\"industryId\":\""
                        + ref("industries", "RETAIL") + "\"}")).andExpect(status().isCreated()));
    }

    @Test
    void anOpportunityRunsFromFirstStageToASale() throws Exception {
        String opp = location(createOpportunity(rep.jwt(), "{\"accountId\":\"" + account + "\",\"stageId\":\"" + stage("PROSPECTING")
                + "\",\"name\":\"Rollout\",\"expectedCloseDate\":\"2026-12-31\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ownerId").value(rep.id()))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.probability").value(10))
                .andExpect(jsonPath("$.countryId").value(ref("countries", "KE")))
                .andExpect(jsonPath("$.industryId").value(ref("industries", "RETAIL"))));

        mvc.perform(get(opp).with(manager.jwt())).andExpect(status().isOk());
        mvc.perform(get(opp).with(outsider.jwt())).andExpect(status().isNotFound());

        mvc.perform(post(opp + "/stage-transitions").with(rep.jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stageId\":\"" + stage("NEEDS_ANALYSIS") + "\"}"))
                .andExpect(status().isPreconditionRequired());
        transition(opp, "NEEDS_ANALYSIS", "\"probability\":45").andExpect(status().isOk()).andExpect(jsonPath("$.probability").value(45));
        transition(opp, "CLOSED_WON", null)
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.rule").value("amount-required"));

        patch(rep.jwt(), opp, "{\"amount\":{\"amount\":\"250000\",\"currency\":\"KES\"}}").andExpect(status().isOk());
        transition(opp, "CLOSED_WON", "\"note\":\"Signed\"")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WON"))
                .andExpect(jsonPath("$.probability").value(100))
                .andExpect(jsonPath("$.closedAt", notNullValue()));

        String oppId = opp.substring(opp.lastIndexOf('/') + 1);
        mvc.perform(get("/api/v1/sales").param("opportunityId", oppId).with(rep.jwt()))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].soldBy").value(rep.id()))
                .andExpect(jsonPath("$.items[0].amount.amount").value("250000.00"))
                .andExpect(jsonPath("$.items[0].saleDate").value(LocalDate.now(ZoneOffset.UTC).toString()));
        mvc.perform(get(opp + "/stage-transitions").with(manager.jwt()))
                .andExpect(jsonPath("$[*].toStageId", contains(stage("PROSPECTING"), stage("NEEDS_ANALYSIS"), stage("CLOSED_WON"))))
                .andExpect(jsonPath("$[0].fromStageId", nullValue()))
                .andExpect(jsonPath("$[2].note").value("Signed"))
                .andExpect(jsonPath("$[2].changedBy").value(rep.subject()));

        // Won is final.
        transition(opp, "PROPOSAL", null).andExpect(jsonPath("$.rule").value("opportunity-won"));
        patch(rep.jwt(), opp, "{\"amount\":{\"amount\":\"1\",\"currency\":\"KES\"}}").andExpect(jsonPath("$.rule").value("opportunity-won"));
        mvc.perform(delete(opp).with(manager.jwt()).header(HttpHeaders.IF_MATCH, "*")).andExpect(jsonPath("$.rule").value("opportunity-won"));
        String sale = jdbc.sql("select id from sales where opportunity_id = ?::uuid").param(oppId).query(String.class).single();
        mvc.perform(delete("/api/v1/sales/" + sale).with(manager.jwt()).header(HttpHeaders.IF_MATCH, "*"))
                .andExpect(jsonPath("$.rule").value("sale-of-won-opportunity"));
    }

    @Test
    void lostDealsReopen() throws Exception {
        String opp = location(createOpportunity(rep.jwt(), "{\"accountId\":\"" + account + "\",\"stageId\":\"" + stage("PROPOSAL") + "\",\"name\":\"Maybe\"}"));
        transition(opp, "CLOSED_LOST", "\"note\":\"Went with a competitor\"")
                .andExpect(jsonPath("$.status").value("LOST")).andExpect(jsonPath("$.probability").value(0));
        mvc.perform(get("/api/v1/opportunities").param("status", "LOST").param("accountId", account).with(rep.jwt()))
                .andExpect(jsonPath("$.items", hasSize(1)));
        transition(opp, "NEGOTIATION", null)
                .andExpect(jsonPath("$.status").value("OPEN")).andExpect(jsonPath("$.closedAt", nullValue()));
    }

    @Test
    void opportunityRules() throws Exception {
        createOpportunity(rep.jwt(), "{\"accountId\":\"" + account + "\",\"stageId\":\"" + stage("CLOSED_WON") + "\",\"name\":\"X\"}")
                .andExpect(jsonPath("$.rule").value("initial-stage-closed"));
        createOpportunity(outsider.jwt(), "{\"accountId\":\"" + account + "\",\"stageId\":\"" + stage("PROSPECTING") + "\",\"name\":\"X\"}")
                .andExpect(jsonPath("$.rule").value("unknown-account"));
        String otherAccount = id(mvc.perform(post("/api/v1/accounts").with(rep.jwt()).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Other\"}")));
        String stranger = id(mvc.perform(post("/api/v1/accounts/" + otherAccount + "/contacts").with(rep.jwt())
                .contentType(MediaType.APPLICATION_JSON).content("{\"firstName\":\"Stranger\"}")));
        createOpportunity(rep.jwt(), "{\"accountId\":\"" + account + "\",\"stageId\":\"" + stage("PROSPECTING") + "\",\"name\":\"X\",\"contactId\":\"" + stranger + "\"}")
                .andExpect(jsonPath("$.rule").value("contact-not-of-account"));
        createOpportunity(rep.jwt(), "{\"accountId\":\"" + account + "\",\"stageId\":\"" + stage("PROSPECTING") + "\",\"name\":\"X\",\"productId\":\"" + UUID.randomUUID() + "\"}")
                .andExpect(jsonPath("$.rule").value("unknown-product"));
        createOpportunity(rep.jwt(), "{\"accountId\":\"" + account + "\",\"stageId\":\"" + stage("PROSPECTING") + "\",\"name\":\"X\",\"ownerId\":\"" + outsider.id() + "\"}")
                .andExpect(status().isForbidden());

        String opp = location(createOpportunity(rep.jwt(), "{\"accountId\":\"" + account + "\",\"stageId\":\"" + stage("PROSPECTING") + "\",\"name\":\"Open\"}"));
        mvc.perform(delete(opp).with(rep.jwt()).header(HttpHeaders.IF_MATCH, "*")).andExpect(status().isForbidden());
        mvc.perform(delete(opp).with(manager.jwt()).header(HttpHeaders.IF_MATCH, "*")).andExpect(status().isNoContent());
    }

    @Test
    void targetsMeasureSales() throws Exception {
        int year = LocalDate.now(ZoneOffset.UTC).getYear();
        String target = location(mvc.perform(post("/api/v1/targets").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"year\":" + year + ",\"userId\":\"" + rep.id() + "\",\"amount\":{\"amount\":\"1000\",\"currency\":\"KES\"}}"))
                .andExpect(status().isCreated()));
        mvc.perform(post("/api/v1/targets").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"year\":" + year + ",\"userId\":\"" + rep.id() + "\",\"amount\":{\"amount\":\"5\",\"currency\":\"KES\"}}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/v1/targets").with(manager.jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"year\":" + year + ",\"amount\":{\"amount\":\"5\",\"currency\":\"KES\"}}"))
                .andExpect(status().isForbidden());

        String opp = location(createOpportunity(rep.jwt(), "{\"accountId\":\"" + account + "\",\"stageId\":\"" + stage("PROPOSAL")
                + "\",\"name\":\"Quota\",\"amount\":{\"amount\":\"250\",\"currency\":\"KES\"}}"));
        transition(opp, "CLOSED_WON", null).andExpect(status().isOk());
        mvc.perform(post("/api/v1/sales").with(rep.jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\":\"" + account + "\",\"saleDate\":\"" + LocalDate.now(ZoneOffset.UTC)
                                + "\",\"amount\":{\"amount\":\"99\",\"currency\":\"USD\"}}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.soldBy").value(rep.id()))
                .andExpect(jsonPath("$.countryId").value(ref("countries", "KE")));

        mvc.perform(get(target + "/attainment").with(rep.jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.achieved.amount").value("250.00"))
                .andExpect(jsonPath("$.percent").value(25.0))
                .andExpect(jsonPath("$.missedSales").value(1));
        mvc.perform(get(target).with(manager.jwt())).andExpect(status().isOk());
        mvc.perform(get(target).with(outsider.jwt())).andExpect(status().isNotFound());
    }

    // ----- helpers

    record Person(String subject, String id, RequestPostProcessor jwt) {}

    private Person person(String role) throws Exception {
        String subject = UUID.randomUUID().toString();
        RequestPostProcessor jwt = TestJwts.person(authorities, subject, "p-" + subject.substring(0, 8) + "@example.com", role);
        String id = JsonPath.read(mvc.perform(get("/api/v1/me").with(jwt)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.profile.id");
        return new Person(subject, id, jwt);
    }

    private ResultActions createOpportunity(RequestPostProcessor caller, String body) throws Exception {
        return mvc.perform(post("/api/v1/opportunities").with(caller).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions transition(String opp, String stageCode, String extra) throws Exception {
        String etag = mvc.perform(get(opp).with(admin())).andReturn().getResponse().getHeader(HttpHeaders.ETAG);
        return mvc.perform(post(opp + "/stage-transitions").with(rep.jwt()).header(HttpHeaders.IF_MATCH, etag)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"stageId\":\"" + stage(stageCode) + "\"" + (extra == null ? "" : "," + extra) + "}"));
    }

    private ResultActions patch(RequestPostProcessor caller, String path, String body) throws Exception {
        String etag = mvc.perform(get(path).with(admin())).andReturn().getResponse().getHeader(HttpHeaders.ETAG);
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch(path).with(caller)
                .header(HttpHeaders.IF_MATCH, etag).contentType(JsonMergePatch.MEDIA_TYPE).content(body));
    }

    private static String location(ResultActions result) {
        return result.andReturn().getResponse().getHeader(HttpHeaders.LOCATION);
    }

    private static String id(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
    }

    private String stage(String code) {
        return ref("sales_stages", code);
    }

    private String ref(String table, String code) {
        return jdbc.sql("select id from " + table + " where code = ? and deleted_at is null").param(code).query(String.class).single();
    }
}
