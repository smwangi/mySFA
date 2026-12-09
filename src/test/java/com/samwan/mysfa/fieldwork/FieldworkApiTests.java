package com.samwan.mysfa.fieldwork;

import static com.samwan.mysfa.shared.security.TestJwts.admin;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.samwan.mysfa.TestcontainersConfiguration;
import com.samwan.mysfa.shared.api.JsonMergePatch;
import com.samwan.mysfa.shared.domain.UuidV7;
import com.samwan.mysfa.shared.security.ApiAuthoritiesConverter;
import com.samwan.mysfa.shared.security.Roles;
import com.samwan.mysfa.shared.security.TestJwts;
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

/** Visits end to end (ADR 0014): a manager, their rep, a colleague who attends, and a stranger. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class FieldworkApiTests {

    static final String START = "2026-12-10T09:00:00Z";
    static final String END = "2026-12-10T10:00:00Z";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ApiAuthoritiesConverter authorities;

    Person manager;
    Person rep;
    Person colleague;
    Person stranger;
    String account;
    String contact;

    @BeforeEach
    void team() throws Exception {
        manager = person(Roles.SALES_MANAGER);
        rep = person(Roles.SALES_REP);
        colleague = person(Roles.SALES_REP);
        stranger = person(Roles.SALES_REP);
        patch(admin(), "/api/v1/users/" + rep.id(), "{\"managerId\":\"" + manager.id() + "\"}").andExpect(status().isOk());
        account = id(mvc.perform(post("/api/v1/accounts").with(rep.jwt()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Field Ltd\"}")).andExpect(status().isCreated()));
        contact = id(mvc.perform(post("/api/v1/accounts/" + account + "/contacts").with(rep.jwt())
                .contentType(MediaType.APPLICATION_JSON).content("{\"firstName\":\"Wanjiku\"}")).andExpect(status().isCreated()));
    }

    @Test
    void aVisitRunsFromScheduleToReport() throws Exception {
        String visit = location(schedule(rep.jwt(), "\"reason\":\"Quarterly review\",\"attendeeIds\":[\"" + colleague.id()
                + "\"],\"contactIds\":[\"" + contact + "\"],\"activityTypeId\":\"" + ref("activity_types", "MEETING")
                + "\",\"visitModeId\":\"" + ref("visit_modes", "IN_PERSON") + "\"")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.leadId").value(rep.id()))
                .andExpect(jsonPath("$.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.postponed").value(false))
                .andExpect(jsonPath("$.attendeeIds", contains(colleague.id())))
                .andExpect(jsonPath("$.contactIds", contains(contact))));

        // The manager and the attendee see it; only the lead's scope changes it; strangers do not see it.
        mvc.perform(get(visit).with(manager.jwt())).andExpect(status().isOk());
        mvc.perform(get(visit).with(colleague.jwt())).andExpect(status().isOk());
        mvc.perform(get("/api/v1/visits").param("accountId", account).with(colleague.jwt())).andExpect(jsonPath("$.items", hasSize(1)));
        patch(colleague.jwt(), visit, "{\"notes\":\"Mine now\"}").andExpect(status().isForbidden());
        mvc.perform(get(visit).with(stranger.jwt())).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/visits").param("accountId", account).with(stranger.jwt())).andExpect(jsonPath("$.items", empty()));

        mvc.perform(post(visit + "/check-in").with(rep.jwt())).andExpect(status().isPreconditionRequired());
        command(visit, "postponements", "{\"scheduledStart\":\"2026-12-11T09:00:00Z\",\"scheduledEnd\":\"2026-12-11T10:30:00Z\",\"reason\":\"Client travelling\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.postponed").value(true))
                .andExpect(jsonPath("$.postponements").value(1))
                .andExpect(jsonPath("$.scheduledStart").value("2026-12-11T09:00:00Z"));
        mvc.perform(get(visit + "/postponements").with(colleague.jwt()))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].fromStart").value(START))
                .andExpect(jsonPath("$[0].reason").value("Client travelling"))
                .andExpect(jsonPath("$[0].postponedBy").value(rep.subject()));

        command(visit, "check-in", "{\"location\":{\"latitude\":-1.286389,\"longitude\":36.817223}}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.checkedInAt", notNullValue()))
                .andExpect(jsonPath("$.checkInLocation.longitude").value(36.817223));
        command(visit, "postponements", "{\"scheduledStart\":\"2026-12-12T09:00:00Z\",\"scheduledEnd\":\"2026-12-12T10:00:00Z\"}")
                .andExpect(jsonPath("$.rule").value("visit-in-progress"));
        command(visit, "complete", "{\"report\":\"Agreed a pilot in three branches\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.notes").value("Agreed a pilot in three branches"));
        command(visit, "check-in", null).andExpect(jsonPath("$.rule").value("visit-completed"));

        // The report stays editable; the visit can be deactivated but not deleted.
        patch(rep.jwt(), visit, "{\"notes\":\"Pilot in four branches\",\"active\":false}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
        mvc.perform(delete(visit).with(manager.jwt()).header(HttpHeaders.IF_MATCH, "*"))
                .andExpect(jsonPath("$.rule").value("visit-completed"));

        // An opportunity can say which visit it came from.
        String visitId = visit.substring(visit.lastIndexOf('/') + 1);
        mvc.perform(post("/api/v1/opportunities").with(rep.jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\":\"" + account + "\",\"stageId\":\"" + ref("sales_stages", "PROSPECTING")
                                + "\",\"name\":\"Pilot\",\"visitId\":\"" + visitId + "\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.visitId").value(visitId));
        mvc.perform(get("/api/v1/opportunities").param("visitId", visitId).with(manager.jwt()))
                .andExpect(jsonPath("$.items", hasSize(1)));
    }

    @Test
    void cancelledVisitsAndDeletes() throws Exception {
        String visit = location(schedule(rep.jwt(), "\"reason\":\"Intro\""));
        command(visit, "cancel", "{\"reason\":\"Client closed\"}")
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancelReason").value("Client closed"));
        command(visit, "complete", null).andExpect(jsonPath("$.rule").value("visit-cancelled"));
        mvc.perform(delete(visit).with(rep.jwt()).header(HttpHeaders.IF_MATCH, "*")).andExpect(status().isForbidden());
        mvc.perform(delete(visit).with(manager.jwt()).header(HttpHeaders.IF_MATCH, "*")).andExpect(status().isNoContent());
        mvc.perform(get(visit).with(manager.jwt())).andExpect(status().isNotFound());
    }

    @Test
    void visitRules() throws Exception {
        schedule(rep.jwt(), "\"reason\":\"X\",\"scheduledStart\":\"" + END + "\",\"scheduledEnd\":\"" + START + "\"", false)
                .andExpect(jsonPath("$.rule").value("invalid-schedule"));
        schedule(stranger.jwt(), "\"reason\":\"X\"").andExpect(jsonPath("$.rule").value("unknown-account"));
        schedule(rep.jwt(), "\"reason\":\"X\",\"attendeeIds\":[\"" + UUID.randomUUID() + "\"]")
                .andExpect(jsonPath("$.rule").value("unknown-attendee"));
        String otherAccount = id(mvc.perform(post("/api/v1/accounts").with(rep.jwt()).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Other\"}")));
        String otherContact = id(mvc.perform(post("/api/v1/accounts/" + otherAccount + "/contacts").with(rep.jwt())
                .contentType(MediaType.APPLICATION_JSON).content("{\"firstName\":\"Other\"}")));
        schedule(rep.jwt(), "\"reason\":\"X\",\"contactIds\":[\"" + otherContact + "\"]")
                .andExpect(jsonPath("$.rule").value("contact-not-of-account"));
        schedule(rep.jwt(), "\"reason\":\"X\",\"leadId\":\"" + stranger.id() + "\"").andExpect(status().isForbidden());
        schedule(manager.jwt(), "\"reason\":\"For my rep\",\"leadId\":\"" + rep.id() + "\"")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.leadId").value(rep.id()));

        // A visit to another account cannot be an opportunity's origin.
        String elsewhere = id(mvc.perform(post("/api/v1/visits").with(rep.jwt()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"accountId\":\"" + otherAccount + "\",\"reason\":\"X\",\"scheduledStart\":\"" + START
                        + "\",\"scheduledEnd\":\"" + END + "\"}")));
        mvc.perform(post("/api/v1/opportunities").with(rep.jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\":\"" + account + "\",\"stageId\":\"" + ref("sales_stages", "PROSPECTING")
                                + "\",\"name\":\"X\",\"visitId\":\"" + elsewhere + "\"}"))
                .andExpect(jsonPath("$.rule").value("visit-not-of-account"));
    }

    @Test
    void clientsMayChooseTheId() throws Exception {
        UUID id = UuidV7.next();
        schedule(rep.jwt(), "\"id\":\"" + id + "\",\"reason\":\"Offline\"")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(id.toString()));
        schedule(rep.jwt(), "\"id\":\"" + id + "\",\"reason\":\"Offline\"").andExpect(status().isConflict());
        schedule(rep.jwt(), "\"id\":\"" + UUID.randomUUID() + "\",\"reason\":\"Random\"")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.idTimeOrdered").exists());
    }

    @Test
    void attendeesComeAndGo() throws Exception {
        String visit = location(schedule(rep.jwt(), "\"reason\":\"Joint call\",\"attendeeIds\":[\"" + colleague.id() + "\"]"));
        mvc.perform(get("/api/v1/visits").param("attendeeId", colleague.id()).with(manager.jwt())).andExpect(jsonPath("$.items", hasSize(1)));
        patch(rep.jwt(), visit, "{\"attendeeIds\":[]}").andExpect(jsonPath("$.attendeeIds", empty()));
        mvc.perform(get(visit).with(colleague.jwt())).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/visits").param("attendeeId", colleague.id()).with(manager.jwt())).andExpect(jsonPath("$.items", empty()));
        patch(rep.jwt(), visit, "{\"attendeeIds\":[\"" + colleague.id() + "\"]}").andExpect(jsonPath("$.attendeeIds", contains(colleague.id())));
        mvc.perform(get(visit).with(colleague.jwt())).andExpect(status().isOk());
    }

    @Test
    void theChangeFeedSyncsChangesAndDeletions() throws Exception {
        String first = id(schedule(rep.jwt(), "\"reason\":\"First\""));
        String second = id(schedule(rep.jwt(), "\"reason\":\"Second\""));

        // A full sync, one change per page.
        String page1 = mvc.perform(get("/api/v1/visits/changes").param("limit", "1").with(rep.jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id", contains(first)))
                .andExpect(jsonPath("$.nextCursor", notNullValue()))
                .andReturn().getResponse().getContentAsString();
        String page2 = mvc.perform(get("/api/v1/visits/changes").param("limit", "1").param("cursor", (String) JsonPath.read(page1, "$.nextCursor"))
                        .with(rep.jwt()))
                .andExpect(jsonPath("$.items[*].id", contains(second)))
                .andExpect(jsonPath("$.items[0].version").value(0))
                .andReturn().getResponse().getContentAsString();
        String cursor = JsonPath.read(page2, "$.nextCursor");
        String since = cursor != null ? JsonPath.read(mvc.perform(get("/api/v1/visits/changes").param("cursor", cursor).with(rep.jwt()))
                .andExpect(jsonPath("$.items", empty())).andExpect(jsonPath("$.nextCursor", nullValue()))
                .andReturn().getResponse().getContentAsString(), "$.nextSince") : JsonPath.read(page2, "$.nextSince");
        assertThat(since).isNotNull();

        patch(rep.jwt(), "/api/v1/visits/" + first, "{\"description\":\"Bring samples\"}").andExpect(status().isOk());
        mvc.perform(delete("/api/v1/visits/" + second).with(manager.jwt()).header(HttpHeaders.IF_MATCH, "*")).andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/visits/changes").param("since", since).with(rep.jwt()))
                .andExpect(jsonPath("$.items[*].id", contains(first)))
                .andExpect(jsonPath("$.items[0].description").value("Bring samples"))
                .andExpect(jsonPath("$.deleted[*].id", contains(second)))
                .andExpect(jsonPath("$.deleted[0].deletedAt", notNullValue()));
        mvc.perform(get("/api/v1/visits/changes").param("since", since).with(manager.jwt()))
                .andExpect(jsonPath("$.deleted[*].id", hasItem(second)));
        mvc.perform(get("/api/v1/visits/changes").with(stranger.jwt()))
                .andExpect(jsonPath("$.items", empty())).andExpect(jsonPath("$.deleted", empty()));
        mvc.perform(get("/api/v1/visits/changes").param("cursor", "bogus").with(rep.jwt())).andExpect(status().isBadRequest());
    }

    @Test
    void attendeesSyncTheVisitsTheyAttend() throws Exception {
        String visit = id(schedule(rep.jwt(), "\"reason\":\"Joint\",\"attendeeIds\":[\"" + colleague.id() + "\"]"));
        mvc.perform(get("/api/v1/visits/changes").with(colleague.jwt()))
                .andExpect(jsonPath("$.items[*].id", contains(visit)));
        mvc.perform(delete("/api/v1/visits/" + visit).with(manager.jwt()).header(HttpHeaders.IF_MATCH, "*")).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/visits/changes").with(colleague.jwt()))
                .andExpect(jsonPath("$.items", empty()))
                .andExpect(jsonPath("$.deleted[*].id", contains(visit)));
    }

    // ----- helpers

    record Person(String subject, String id, RequestPostProcessor jwt) {}

    private Person person(String role) throws Exception {
        String subject = UUID.randomUUID().toString();
        RequestPostProcessor jwt = TestJwts.person(authorities, subject, "f-" + subject.substring(0, 8) + "@example.com", role);
        String id = JsonPath.read(mvc.perform(get("/api/v1/me").with(jwt)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.profile.id");
        return new Person(subject, id, jwt);
    }

    private ResultActions schedule(RequestPostProcessor caller, String fields) throws Exception {
        return schedule(caller, fields, true);
    }

    private ResultActions schedule(RequestPostProcessor caller, String fields, boolean withTimes) throws Exception {
        String times = withTimes ? ",\"scheduledStart\":\"" + START + "\",\"scheduledEnd\":\"" + END + "\"" : "";
        return mvc.perform(post("/api/v1/visits").with(caller).contentType(MediaType.APPLICATION_JSON)
                .content("{\"accountId\":\"" + account + "\"," + fields + times + "}"));
    }

    private ResultActions command(String visit, String command, String body) throws Exception {
        String etag = mvc.perform(get(visit).with(admin())).andReturn().getResponse().getHeader(HttpHeaders.ETAG);
        var request = post(visit + "/" + command).with(rep.jwt()).header(HttpHeaders.IF_MATCH, etag);
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mvc.perform(request);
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

    private String ref(String table, String code) {
        return jdbc.sql("select id from " + table + " where code = ? and deleted_at is null").param(code).query(String.class).single();
    }
}
