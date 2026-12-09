package com.samwan.mysfa.assistant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.samwan.mysfa.TestcontainersConfiguration;
import com.samwan.mysfa.shared.security.ApiAuthoritiesConverter;
import com.samwan.mysfa.shared.security.Roles;
import com.samwan.mysfa.shared.security.TestJwts;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.client.ResourceAccessException;

/**
 * The assistant end to end (ADR 0016) with a scripted model: real tools, real scoping, real
 * persistence. Each script step sees the prompt and returns the model's reply.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, AssistantApiTests.Model.class})
class AssistantApiTests {

    @TestConfiguration(proxyBeanMethods = false)
    static class Model {

        @Bean
        @Primary
        ScriptedModel scriptedModel() {
            return new ScriptedModel();
        }
    }

    static class ScriptedModel implements ChatModel {

        final Deque<Function<Prompt, AssistantMessage>> script = new ArrayDeque<>();
        final List<Prompt> prompts = new CopyOnWriteArrayList<>();

        @Override
        public synchronized ChatResponse call(Prompt prompt) {
            prompts.add(prompt);
            Function<Prompt, AssistantMessage> step = script.poll();
            if (step == null) {
                throw new IllegalStateException("The model was called more often than scripted");
            }
            return new ChatResponse(List.of(new Generation(step.apply(prompt))));
        }

        void says(String text) {
            script.add(p -> new AssistantMessage(text));
        }

        void calls(String tool, String arguments) {
            script.add(p -> AssistantMessage.builder().content("")
                    .toolCalls(List.of(new AssistantMessage.ToolCall("call-" + script.size(), "function", tool, arguments))).build());
        }

        /** What the tools answered in the last prompt. */
        String lastToolResult() {
            List<Message> messages = prompts.getLast().getInstructions();
            return ((ToolResponseMessage) messages.getLast()).getResponses().getFirst().responseData();
        }
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ApiAuthoritiesConverter authorities;

    @Autowired
    ScriptedModel model;

    Person rep;
    Person stranger;
    String repAccount;
    String strangerAccount;

    @BeforeEach
    void world() throws Exception {
        model.script.clear();
        model.prompts.clear();
        rep = person(Roles.SALES_REP);
        stranger = person(Roles.SALES_REP);
        tag = UUID.randomUUID().toString().substring(0, 6);
        repAccount = account(rep, "Acme " + tag + " Rep Ltd");
        strangerAccount = account(stranger, "Acme " + tag + " Stranger Ltd");
        mvc.perform(post("/api/v1/accounts/" + strangerAccount + "/contacts").with(stranger.jwt())
                .contentType(MediaType.APPLICATION_JSON).content("{\"firstName\":\"Secret\"}")).andExpect(status().isCreated());
    }

    String tag;

    @Test
    void readsOnlyWhatTheUserMaySee() throws Exception {
        model.calls("findAccounts", "{\"name\":\"Acme " + tag + "\"}");
        model.says("You have one Acme account.");

        String conversation = JsonPath.read(ask(rep, null, "Which Acme accounts do I have?")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.answer").value("You have one Acme account."))
                .andExpect(jsonPath("$.actions[0].tool").value("findAccounts"))
                .andExpect(jsonPath("$.actions[0].status").value("DONE"))
                .andExpect(jsonPath("$.actions[0].requiresConfirmation").value(false))
                .andExpect(jsonPath("$.conversation.title").value("Which Acme accounts do I have?"))
                .andReturn().getResponse().getContentAsString(), "$.conversation.id");
        assertThat(model.lastToolResult()).contains(repAccount).doesNotContain(strangerAccount);
        assertThat(model.prompts.getFirst().getInstructions().getFirst()).isInstanceOf(SystemMessage.class);
        assertThat(model.prompts.getFirst().getInstructions().getFirst().getText()).contains("roles: SALES_REP");

        model.calls("accountContacts", "{\"accountId\":\"" + strangerAccount + "\"}");
        model.says("I cannot find that account.");
        ask(rep, conversation, "Who works at the other one?").andExpect(status().isOk());
        assertThat(model.lastToolResult()).contains("was not found").doesNotContain("Secret");
        assertThat(model.prompts.getLast().getInstructions()).hasSize(1 + 7);

        mvc.perform(get("/api/v1/assistant/conversations/" + conversation).with(rep.jwt()))
                .andExpect(jsonPath("$.entries[*].role").value(org.hamcrest.Matchers.contains(
                        "user", "assistant", "assistant", "user", "assistant", "assistant")))
                .andExpect(jsonPath("$.entries[1].actions[0].tool").value("findAccounts"))
                .andExpect(jsonPath("$.conversation.messageCount").value(8));
    }

    @Test
    void changesWaitForTheUsersConfirmation() throws Exception {
        model.calls("scheduleVisit", "{\"accountId\":\"" + repAccount + "\",\"reason\":\"Demo\","
                + "\"start\":\"2027-02-01T09:00:00Z\",\"end\":\"2027-02-01T10:00:00Z\"}");
        String body = ask(rep, null, "Book a demo with Acme on 1 February at 9")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.conversation.awaitingDecision").value(true))
                .andExpect(jsonPath("$.actions[0].status").value("AWAITING_CONFIRMATION"))
                .andExpect(jsonPath("$.actions[0].requiresConfirmation").value(true))
                .andReturn().getResponse().getContentAsString();
        String conversation = JsonPath.read(body, "$.conversation.id");
        String action = JsonPath.read(body, "$.actions[0].id");
        assertThat(visits(repAccount)).isZero();

        ask(rep, conversation, "And another thing").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.rule").value("actions-awaiting-decision"));
        decide(rep, conversation, "{\"actionId\":\"nope\",\"allow\":true}").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.rule").value("invalid-decisions"));
        decide(stranger, conversation, "{\"actionId\":\"" + action + "\",\"allow\":true}").andExpect(status().isNotFound());
        assertThat(visits(repAccount)).isZero();

        model.says("Done: the demo is booked.");
        decide(rep, conversation, "{\"actionId\":\"" + action + "\",\"allow\":true}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("Done: the demo is booked."))
                .andExpect(jsonPath("$.actions[0].status").value("DONE"))
                .andExpect(jsonPath("$.conversation.awaitingDecision").value(false));
        assertThat(visits(repAccount)).isOne();
        assertThat(jdbc.sql("select lead_id::text from visits where account_id = ?::uuid").param(repAccount)
                .query(String.class).single()).isEqualTo(rep.id());
        assertThat(model.lastToolResult()).contains("\"status\":\"SCHEDULED\"");

        decide(rep, conversation, "{\"actionId\":\"" + action + "\",\"allow\":true}").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.rule").value("nothing-to-decide"));
    }

    @Test
    void declinedActionsDoNotRun() throws Exception {
        model.calls("logCompletedVisit", "{\"accountId\":\"" + repAccount + "\",\"reason\":\"Review\","
                + "\"start\":\"2026-12-01T09:00:00Z\",\"end\":\"2026-12-01T10:00:00Z\",\"report\":\"Went well\"}");
        String body = ask(rep, null, "Log yesterday's review with Acme").andReturn().getResponse().getContentAsString();
        String conversation = JsonPath.read(body, "$.conversation.id");
        String action = JsonPath.read(body, "$.actions[0].id");

        model.says("All right, nothing was saved.");
        decide(rep, conversation, "{\"actionId\":\"" + action + "\",\"allow\":false,\"reason\":\"wrong day\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actions[0].status").value("DECLINED"));
        assertThat(model.lastToolResult()).isEqualTo("The user declined this action: wrong day");
        assertThat(visits(repAccount)).isZero();
    }

    @Test
    void summarisesOnlyTheUsersPipeline() throws Exception {
        opportunity(rep, repAccount, "PROPOSAL", "Rep deal", "1000.00");
        String win = opportunity(rep, repAccount, "PROPOSAL", "Rep win", "250.00");
        String etag = mvc.perform(get(win).with(rep.jwt())).andReturn().getResponse().getHeader("ETag");
        mvc.perform(post(win + "/stage-transitions").with(rep.jwt()).header("If-Match", etag).contentType(MediaType.APPLICATION_JSON)
                .content("{\"stageId\":\"" + stageId("CLOSED_WON") + "\"}")).andExpect(status().is2xxSuccessful());
        opportunity(stranger, strangerAccount, "PROPOSAL", "Stranger deal", "99999.00");

        model.calls("pipelineSummary", "{}");
        model.calls("openOpportunities", "{\"accountId\":\"" + repAccount + "\"}");
        model.says("One open deal, one won.");
        ask(rep, null, "How is my pipeline?").andExpect(status().isCreated())
                .andExpect(jsonPath("$.actions[*].tool").value(org.hamcrest.Matchers.contains("pipelineSummary", "openOpportunities")));

        String summary = ((ToolResponseMessage) model.prompts.get(1).getInstructions().getLast()).getResponses().getFirst().responseData();
        assertThat(JsonPath.<List<Integer>>read(summary, "$.openByStage[*].count")).containsExactly(1);
        assertThat(JsonPath.<String>read(summary, "$.openByStage[0].stage")).isNotBlank();
        assertThat(JsonPath.<Double>read(summary, "$.openByStage[0].amount[0].amount")).isEqualTo(1000.0);
        assertThat(JsonPath.<Double>read(summary, "$.won.amount[0].amount")).isEqualTo(250.0);
        assertThat(summary).doesNotContain("99999");
        assertThat(model.lastToolResult()).contains("Rep deal").doesNotContain("Rep win", "Stranger deal");
    }

    @Test
    void conversationsArePrivate() throws Exception {
        model.says("Hello.");
        String conversation = JsonPath.read(ask(rep, null, "Hi").andReturn().getResponse().getContentAsString(),
                "$.conversation.id");
        String path = "/api/v1/assistant/conversations/" + conversation;
        mvc.perform(get(path).with(stranger.jwt())).andExpect(status().isNotFound());
        ask(stranger, conversation, "What did they ask?").andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/assistant/conversations").with(stranger.jwt())).andExpect(jsonPath("$.items", hasSize(0)));
        mvc.perform(get("/api/v1/assistant/conversations").with(rep.jwt())).andExpect(jsonPath("$.items[0].id").value(conversation));
        mvc.perform(delete(path).with(stranger.jwt())).andExpect(status().isNotFound());
        mvc.perform(delete(path).with(rep.jwt())).andExpect(status().isNoContent());
        mvc.perform(get(path).with(rep.jwt())).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/assistant/conversations").with(TestJwts.integration()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"question\":\"hi\"}")).andExpect(status().isForbidden());
    }

    @Test
    void anUnreachableModelIs503() throws Exception {
        model.script.add(p -> {
            throw new ResourceAccessException("Connection refused");
        });
        ask(rep, null, "Hi").andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("The AI model is not available right now."));
    }

    record Person(String subject, String id, RequestPostProcessor jwt) {}

    private Person person(String role) throws Exception {
        String subject = UUID.randomUUID().toString();
        RequestPostProcessor jwt = TestJwts.person(authorities, subject, "ai-" + subject.substring(0, 8) + "@example.com", role);
        String id = JsonPath.read(mvc.perform(get("/api/v1/me").with(jwt)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.profile.id");
        return new Person(subject, id, jwt);
    }

    private String account(Person owner, String name) throws Exception {
        return JsonPath.read(mvc.perform(post("/api/v1/accounts").with(owner.jwt()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + name + "\"}")).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");
    }

    private String stageId(String code) {
        return jdbc.sql("select id from sales_stages where code = ? and deleted_at is null").param(code).query(String.class).single();
    }

    private String opportunity(Person owner, String account, String stage, String name, String amount) throws Exception {
        String stageId = stageId(stage);
        return mvc.perform(post("/api/v1/opportunities").with(owner.jwt()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"accountId\":\"" + account + "\",\"stageId\":\"" + stageId + "\",\"name\":\"" + name
                        + "\",\"amount\":{\"amount\":\"" + amount + "\",\"currency\":\"KES\"}}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
    }

    private ResultActions ask(Person who, String conversation, String question) throws Exception {
        String path = conversation == null ? "/api/v1/assistant/conversations"
                : "/api/v1/assistant/conversations/" + conversation + "/messages";
        return mvc.perform(post(path).with(who.jwt()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"question\":\"" + question + "\"}"));
    }

    private ResultActions decide(Person who, String conversation, String decision) throws Exception {
        return mvc.perform(post("/api/v1/assistant/conversations/" + conversation + "/decisions").with(who.jwt())
                .contentType(MediaType.APPLICATION_JSON).content("{\"decisions\":[" + decision + "]}"));
    }

    private int visits(String account) {
        return jdbc.sql("select count(*) from visits where account_id = ?::uuid").param(account).query(Integer.class).single();
    }
}
