package com.samwan.mysfa.notifications;

import static com.samwan.mysfa.shared.security.TestJwts.admin;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.samwan.mysfa.TestcontainersConfiguration;
import com.samwan.mysfa.notifications.application.EmailDispatcher;
import com.samwan.mysfa.notifications.application.EmailSender;
import com.samwan.mysfa.notifications.application.VisitAlerts;
import com.samwan.mysfa.shared.api.JsonMergePatch;
import com.samwan.mysfa.shared.security.ApiAuthoritiesConverter;
import com.samwan.mysfa.shared.security.Roles;
import com.samwan.mysfa.shared.security.TestJwts;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Email notifications (ADR 0015) through a fake mail server that records what it is given. */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, NotificationsApiTests.FakeMail.class})
class NotificationsApiTests {

    @TestConfiguration(proxyBeanMethods = false)
    static class FakeMail {

        @Bean
        @Primary
        FakeSender fakeSender() {
            return new FakeSender();
        }
    }

    record Sent(String to, String subject, String body) {}

    static class FakeSender implements EmailSender {

        final List<Sent> sent = new CopyOnWriteArrayList<>();
        final Deque<Result> scripted = new ArrayDeque<>();

        @Override
        public synchronized Result send(String to, String subject, String body) {
            Result result = scripted.isEmpty() ? Result.accepted("250", "OK") : scripted.poll();
            if (result.accepted()) {
                sent.add(new Sent(to, subject, body));
            }
            return result;
        }
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ApiAuthoritiesConverter authorities;

    @Autowired
    FakeSender mail;

    @Autowired
    EmailDispatcher dispatcher;

    @Autowired
    VisitAlerts alerts;

    Person manager;
    Person rep;
    Person colleague;

    @BeforeEach
    void team() throws Exception {
        dispatcher.dispatchDue();
        mail.sent.clear();
        mail.scripted.clear();
        manager = person(Roles.SALES_MANAGER);
        rep = person(Roles.SALES_REP);
        colleague = person(Roles.SALES_REP);
        patch(admin(), "/api/v1/users/" + rep.id(), "{\"managerId\":\"" + manager.id() + "\"}").andExpect(status().isOk());
    }

    @Test
    void peopleHearAboutWorkGivenToThemButNotWorkTheyTookThemselves() throws Exception {
        String given = account(manager.jwt(), "Given Ltd", rep.id());
        account(rep.jwt(), "Own Ltd", null);
        schedule(rep.jwt(), given, "Kick-off", Instant.parse("2027-01-11T09:00:00Z"), colleague.id());

        assertThat(kinds(rep)).containsExactly("ACCOUNT_ASSIGNED");
        assertThat(kinds(colleague)).containsExactly("VISIT_ASSIGNED");

        dispatcher.dispatchDue();
        assertThat(mail.sent).extracting(Sent::to).contains(rep.email(), colleague.email());
        assertThat(mail.sent).filteredOn(s -> s.to().equals(rep.email())).singleElement()
                .satisfies(s -> assertThat(s.subject()).isEqualTo("Account assigned to you: Given Ltd"));
        assertThat(mail.sent).filteredOn(s -> s.to().equals(colleague.email())).singleElement()
                .satisfies(s -> assertThat(s.body()).contains("Given Ltd", "Kick-off", "Mon 11 Jan 2027, 09:00 UTC"));

        String message = JsonPath.read(mvc.perform(get("/api/v1/notifications/emails").with(admin())
                        .param("recipientUserId", rep.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].status").value("SENT"))
                .andExpect(jsonPath("$.items[0].kind").value("ACCOUNT_ASSIGNED"))
                .andExpect(jsonPath("$.items[0].createdBy").value(manager.subject()))
                .andReturn().getResponse().getContentAsString(), "$.items[0].id");
        mvc.perform(get("/api/v1/notifications/emails/" + message).with(admin()))
                .andExpect(jsonPath("$.body").value(containsString("Given Ltd")))
                .andExpect(jsonPath("$.deliveryAttempts", hasSize(1)))
                .andExpect(jsonPath("$.deliveryAttempts[0].succeeded").value(true))
                .andExpect(jsonPath("$.deliveryAttempts[0].responseCode").value("250"));
    }

    @Test
    void failedDeliveriesAreRetriedThenGivenUpAndCanBeRetriedByHand() throws Exception {
        account(manager.jwt(), "Bouncy Ltd", rep.id());
        String message = jdbc.sql("select id from email_messages where recipient_user_id = ?::uuid").param(rep.id())
                .query(String.class).single();
        String path = "/api/v1/notifications/emails/" + message;

        mail.scripted.add(EmailSender.Result.failed(false, "421", "Service not available"));
        dispatcher.dispatchDue();
        mvc.perform(get(path).with(admin()))
                .andExpect(jsonPath("$.summary.status").value("PENDING"))
                .andExpect(jsonPath("$.summary.attempts").value(1))
                .andExpect(jsonPath("$.summary.nextAttemptAt").value(notNullValue()))
                .andExpect(jsonPath("$.summary.lastError").value("Service not available"));
        dispatcher.dispatchDue();
        assertThat(mail.scripted).isEmpty();
        mvc.perform(get(path).with(admin())).andExpect(jsonPath("$.summary.attempts").value(1));

        jdbc.sql("update email_messages set next_attempt_at = now() - interval '1 second' where id = ?::uuid").param(message).update();
        mail.scripted.add(EmailSender.Result.failed(true, "550", "No such user"));
        dispatcher.dispatchDue();
        mvc.perform(get(path).with(admin()))
                .andExpect(jsonPath("$.summary.status").value("FAILED"))
                .andExpect(jsonPath("$.deliveryAttempts[*].responseCode").value(org.hamcrest.Matchers.contains("421", "550")));
        mvc.perform(get("/api/v1/notifications/emails").with(admin()).param("status", "FAILED")
                        .param("recipient", rep.email().toUpperCase()))
                .andExpect(jsonPath("$.items[0].id").value(message));

        mvc.perform(post(path + "/retry").with(rep.jwt())).andExpect(status().isForbidden());
        mvc.perform(post(path + "/retry").with(admin())).andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.status").value("PENDING"));
        dispatcher.dispatchDue();
        mvc.perform(get(path).with(admin())).andExpect(jsonPath("$.summary.status").value("SENT"))
                .andExpect(jsonPath("$.deliveryAttempts", hasSize(3)));
        mvc.perform(post(path + "/retry").with(admin())).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.rule").value("email-not-failed"));
    }

    @Test
    void activityAlertsRemindAndNudgeOnceEachForThoseWhoWantThem() throws Exception {
        jdbc.sql("update users set activity_alerts = false where id = ?::uuid").param(colleague.id()).update();
        String account = account(rep.jwt(), "Alert Ltd", null);
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        String soon = schedule(rep.jwt(), account, "Soon", now.plus(2, ChronoUnit.HOURS), colleague.id());
        schedule(rep.jwt(), account, "Forgotten", now.minus(5, ChronoUnit.HOURS), null);
        schedule(rep.jwt(), account, "Far off", now.plus(3, ChronoUnit.DAYS), null);

        alerts.queueDue();
        assertThat(kinds(rep)).containsExactlyInAnyOrder("VISIT_REMINDER", "VISIT_OVERDUE");
        assertThat(kinds(colleague)).containsExactly("VISIT_ASSIGNED");

        alerts.queueDue();
        assertThat(kinds(rep)).hasSize(2);

        String etag = mvc.perform(get(soon).with(rep.jwt())).andReturn().getResponse().getHeader(HttpHeaders.ETAG);
        mvc.perform(post(soon + "/postponements").with(rep.jwt()).header(HttpHeaders.IF_MATCH, etag)
                .contentType(MediaType.APPLICATION_JSON).content("{\"scheduledStart\":\"" + now.plus(3, ChronoUnit.HOURS)
                        + "\",\"scheduledEnd\":\"" + now.plus(4, ChronoUnit.HOURS) + "\"}")).andExpect(status().isOk());
        alerts.queueDue();
        assertThat(kinds(rep)).containsExactlyInAnyOrder("VISIT_REMINDER", "VISIT_OVERDUE", "VISIT_REMINDER");

        dispatcher.dispatchDue();
        assertThat(mail.sent).filteredOn(s -> s.to().equals(rep.email())).extracting(Sent::subject)
                .anySatisfy(subject -> assertThat(subject).startsWith("Overdue: visit to Alert Ltd"));
    }

    record Person(String subject, String id, String email, RequestPostProcessor jwt) {}

    private Person person(String role) throws Exception {
        String subject = UUID.randomUUID().toString();
        String email = "n-" + subject.substring(0, 8) + "@example.com";
        RequestPostProcessor jwt = TestJwts.person(authorities, subject, email, role);
        String id = JsonPath.read(mvc.perform(get("/api/v1/me").with(jwt)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.profile.id");
        return new Person(subject, id, email, jwt);
    }

    private List<String> kinds(Person person) {
        return jdbc.sql("select kind from email_messages where recipient_user_id = ?::uuid order by id").param(person.id())
                .query(String.class).list();
    }

    private String account(RequestPostProcessor caller, String name, String ownerId) throws Exception {
        String owner = ownerId == null ? "" : ",\"ownerId\":\"" + ownerId + "\"";
        return JsonPath.read(mvc.perform(post("/api/v1/accounts").with(caller).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + name + "\"" + owner + "}")).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");
    }

    private String schedule(RequestPostProcessor caller, String account, String reason, Instant start, String attendee)
            throws Exception {
        String attendees = attendee == null ? "" : ",\"attendeeIds\":[\"" + attendee + "\"]";
        return mvc.perform(post("/api/v1/visits").with(caller).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\":\"" + account + "\",\"reason\":\"" + reason + "\",\"scheduledStart\":\""
                                + start + "\",\"scheduledEnd\":\"" + start.plus(1, ChronoUnit.HOURS) + "\"" + attendees + "}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getHeader(HttpHeaders.LOCATION);
    }

    private ResultActions patch(RequestPostProcessor caller, String path, String body) throws Exception {
        String etag = mvc.perform(get(path).with(admin())).andReturn().getResponse().getHeader(HttpHeaders.ETAG);
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch(path).with(caller)
                .header(HttpHeaders.IF_MATCH, etag).contentType(JsonMergePatch.MEDIA_TYPE).content(body));
    }
}
