package com.samwan.mysfa.customers;

import static com.samwan.mysfa.shared.security.TestJwts.admin;
import static com.samwan.mysfa.shared.security.TestJwts.integration;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.samwan.mysfa.TestcontainersConfiguration;
import com.samwan.mysfa.shared.api.JsonMergePatch;
import com.samwan.mysfa.shared.security.ApiAuthoritiesConverter;
import com.samwan.mysfa.shared.security.Roles;
import com.samwan.mysfa.shared.security.TestJwts;
import java.util.Locale;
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

/**
 * Accounts and contacts end to end (ADR 0011), above all the data scoping: a team of a manager
 * with one rep, and a rep outside the team.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class CustomersApiTests {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ApiAuthoritiesConverter authorities;

    Person manager;
    Person rep;
    Person outsider;

    @BeforeEach
    void team() throws Exception {
        manager = person(Roles.SALES_MANAGER);
        rep = person(Roles.SALES_REP);
        outsider = person(Roles.SALES_REP);
        patch(admin(), "/api/v1/users/" + rep.id(), "{\"managerId\":\"" + manager.id() + "\"}").andExpect(status().isOk());
    }

    @Test
    void repsOwnWhatTheyCreateAndOnlyTheirTeamSeesIt() throws Exception {
        String account = createAccount(rep.jwt(), "{\"name\":\"Acme Ltd\"}")
                .andExpect(jsonPath("$.ownerId").value(rep.id()))
                .andExpect(jsonPath("$.createdBy").value(rep.subject()))
                .andReturn().getResponse().getHeader(HttpHeaders.LOCATION);

        mvc.perform(get(account).with(rep.jwt())).andExpect(status().isOk());
        mvc.perform(get(account).with(manager.jwt())).andExpect(status().isOk());
        mvc.perform(get(account).with(admin())).andExpect(status().isOk());
        mvc.perform(get(account).with(integration())).andExpect(status().isOk());
        mvc.perform(get(account).with(outsider.jwt())).andExpect(status().isNotFound());

        mvc.perform(get("/api/v1/accounts").param("limit", "100").with(outsider.jwt()))
                .andExpect(jsonPath("$.items[*].ownerId", not(hasItem(rep.id()))));
        mvc.perform(get("/api/v1/accounts").param("ownerId", rep.id()).with(manager.jwt()))
                .andExpect(jsonPath("$.items[*].name", contains("Acme Ltd")));
    }

    @Test
    void ownershipStaysInsideTheTeam() throws Exception {
        String account = createAccount(manager.jwt(), "{\"name\":\"Team account\",\"ownerId\":\"" + rep.id() + "\"}")
                .andExpect(jsonPath("$.ownerId").value(rep.id()))
                .andReturn().getResponse().getHeader(HttpHeaders.LOCATION);

        // A rep cannot give an account away, or create one for someone else.
        patch(rep.jwt(), account, "{\"ownerId\":\"" + outsider.id() + "\"}").andExpect(status().isForbidden());
        createAccount(rep.jwt(), "{\"name\":\"X\",\"ownerId\":\"" + manager.id() + "\"}", 403);
        // A manager reassigns within the team, not outside it.
        patch(manager.jwt(), account, "{\"ownerId\":\"" + manager.id() + "\"}").andExpect(status().isOk());
        patch(manager.jwt(), account, "{\"ownerId\":\"" + outsider.id() + "\"}").andExpect(status().isForbidden());
        // Only unrestricted callers leave an account unassigned.
        patch(manager.jwt(), account, "{\"ownerId\":null}").andExpect(status().isForbidden());
        patch(admin(), account, "{\"ownerId\":\"" + outsider.id() + "\"}").andExpect(status().isOk());
        mvc.perform(get(account).with(outsider.jwt())).andExpect(status().isOk());
        mvc.perform(get(account).with(rep.jwt())).andExpect(status().isNotFound());
    }

    @Test
    void integrationsCreateUnassignedAccounts() throws Exception {
        String account = createAccount(integration(), "{\"name\":\"From ERP\"}")
                .andExpect(jsonPath("$.ownerId").value(nullValue()))
                .andReturn().getResponse().getHeader(HttpHeaders.LOCATION);
        mvc.perform(get(account).with(manager.jwt())).andExpect(status().isNotFound());
        mvc.perform(get(account).with(admin())).andExpect(status().isOk());
    }

    @Test
    void aPermissionCanOpenEveryAccount() throws Exception {
        String account = createAccount(rep.jwt(), "{\"name\":\"Private\"}").andReturn().getResponse().getHeader(HttpHeaders.LOCATION);
        String group = JsonPath.read(mvc.perform(post("/api/v1/user-groups").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + code("BACK_OFFICE") + "\",\"name\":\"Back office\",\"permissions\":[\"CUSTOMERS_ACCESS_ALL\"]}"))
                .andReturn().getResponse().getContentAsString(), "$.id");
        patch(admin(), "/api/v1/users/" + outsider.id(), "{\"groupIds\":[\"" + group + "\"]}").andExpect(status().isOk());

        mvc.perform(get(account).with(outsider.jwt())).andExpect(status().isOk());
    }

    @Test
    void accountsCarryClassificationTerritoryAndAddresses() throws Exception {
        String kenya = id("countries", "KE");
        String region = JsonPath.read(mvc.perform(post("/api/v1/regions").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"countryId\":\"" + kenya + "\",\"code\":\"" + code("NAIROBI") + "\",\"name\":\"Nairobi\"}"))
                .andReturn().getResponse().getContentAsString(), "$.id");
        String body = "{\"name\":\"Duka Retail\",\"industryId\":\"" + id("industries", "RETAIL") + "\","
                + "\"accountTypeId\":\"" + id("account_types", "CUSTOMER") + "\",\"ratingId\":\"" + id("account_ratings", "HOT") + "\","
                + "\"website\":\"https://duka.example\",\"email\":\"info@duka.example\",\"phone\":\"+254 20 1234567\","
                + "\"countryId\":\"" + kenya + "\",\"regionId\":\"" + region + "\","
                + "\"physicalAddress\":{\"line1\":\"Moi Avenue 5\",\"city\":\"Nairobi\",\"county\":\"Nairobi County\"},"
                + "\"postalAddress\":{\"line1\":\"P.O. Box 123\",\"postalCode\":\"00100\",\"city\":\"Nairobi\"}}";
        String account = createAccount(rep.jwt(), body)
                .andExpect(jsonPath("$.physicalAddress.county").value("Nairobi County"))
                .andExpect(jsonPath("$.postalAddress.postalCode").value("00100"))
                .andReturn().getResponse().getHeader(HttpHeaders.LOCATION);

        // Merge patch edits one address field and leaves the rest.
        patch(rep.jwt(), account, "{\"physicalAddress\":{\"line2\":\"3rd floor\"}}")
                .andExpect(jsonPath("$.physicalAddress.line1").value("Moi Avenue 5"))
                .andExpect(jsonPath("$.physicalAddress.line2").value("3rd floor"));
        mvc.perform(get("/api/v1/accounts").param("name", "DUKA").param("regionId", region).with(rep.jwt()))
                .andExpect(jsonPath("$.items[*].name", contains("Duka Retail")));

        createAccount(rep.jwt(), "{\"name\":\"X\",\"countryId\":\"" + id("countries", "UG") + "\",\"regionId\":\"" + region + "\"}", 422);
        createAccount(rep.jwt(), "{\"name\":\"X\",\"industryId\":\"" + UUID.randomUUID() + "\"}", 422);
        createAccount(rep.jwt(), "{\"name\":\"X\",\"website\":\"ftp://nope\"}", 400);
    }

    @Test
    void contactsHaveLabelledEmailsAndPhones() throws Exception {
        String account = createAccount(rep.jwt(), "{\"name\":\"Contacts Inc\"}").andReturn().getResponse().getHeader(HttpHeaders.LOCATION);
        String contact = mvc.perform(post(account + "/contacts").with(rep.jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Wanjiru\",\"lastName\":\"Kamau\",\"jobTitle\":\"Buyer\","
                                + "\"contactTypeId\":\"" + id("contact_types", "DECISION_MAKER") + "\","
                                + "\"emails\":[{\"address\":\"W.Kamau@Contacts.example\"},{\"address\":\"wk@home.example\",\"label\":\"HOME\"}],"
                                + "\"phones\":[{\"number\":\"+254 712 345678\",\"label\":\"MOBILE\",\"primary\":true}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.emails[0].address").value("w.kamau@contacts.example"))
                .andExpect(jsonPath("$.emails[0].primary").value(true))
                .andExpect(jsonPath("$.emails[1].label").value("HOME"))
                .andExpect(jsonPath("$.phones[0].label").value("MOBILE"))
                .andReturn().getResponse().getHeader(HttpHeaders.LOCATION);

        // Replacing only the emails still changes the ETag.
        String patched = patch(rep.jwt(), contact, "{\"emails\":[{\"address\":\"wk@home.example\",\"label\":\"HOME\",\"primary\":true}]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emails[*].address", contains("wk@home.example")))
                .andReturn().getResponse().getHeader(HttpHeaders.ETAG);
        assertThat(patched).isNotEqualTo("\"0\"");
        mvc.perform(get(contact).with(rep.jwt())).andExpect(header().string(HttpHeaders.ETAG, patched));

        patch(rep.jwt(), contact, "{\"emails\":[{\"address\":\"a@x.example\"},{\"address\":\"A@X.example\"}]}")
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.rule").value("duplicate-email"));

        mvc.perform(get(contact).with(outsider.jwt())).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/contacts").param("name", "kamau").with(manager.jwt()))
                .andExpect(jsonPath("$.items[*].firstName", contains("Wanjiru")));
        mvc.perform(get("/api/v1/contacts").param("name", "kamau").with(outsider.jwt()))
                .andExpect(jsonPath("$.items[*].firstName", not(hasItem("Wanjiru"))));
        mvc.perform(post(account + "/contacts").with(outsider.jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Sneaky\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void repsDeactivateAccountsManagersDeleteThem() throws Exception {
        String account = createAccount(rep.jwt(), "{\"name\":\"Short-lived\"}").andReturn().getResponse().getHeader(HttpHeaders.LOCATION);
        String contact = mvc.perform(post(account + "/contacts").with(rep.jwt()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"firstName\":\"Gone\"}")).andReturn().getResponse().getHeader(HttpHeaders.LOCATION);

        mvc.perform(delete(account).with(rep.jwt()).header(HttpHeaders.IF_MATCH, "*")).andExpect(status().isForbidden());
        patch(rep.jwt(), account, "{\"active\":false}").andExpect(jsonPath("$.active").value(false));

        mvc.perform(delete(account).with(manager.jwt()).header(HttpHeaders.IF_MATCH, "*")).andExpect(status().isNoContent());
        mvc.perform(get(account).with(manager.jwt())).andExpect(status().isNotFound());
        mvc.perform(get(contact).with(manager.jwt())).andExpect(status().isNotFound());
        assertThat(jdbc.sql("select count(*) from contacts where id = ?::uuid and deleted_at is not null")
                .param(contact.substring(contact.lastIndexOf('/') + 1)).query(Long.class).single()).isEqualTo(1);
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

    private ResultActions createAccount(RequestPostProcessor caller, String body) throws Exception {
        return mvc.perform(post("/api/v1/accounts").with(caller).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
    }

    private void createAccount(RequestPostProcessor caller, String body, int expectedStatus) throws Exception {
        mvc.perform(post("/api/v1/accounts").with(caller).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is(expectedStatus));
    }

    private ResultActions patch(RequestPostProcessor caller, String path, String body) throws Exception {
        String etag = mvc.perform(get(path).with(admin())).andReturn().getResponse().getHeader(HttpHeaders.ETAG);
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch(path).with(caller)
                .header(HttpHeaders.IF_MATCH, etag).contentType(JsonMergePatch.MEDIA_TYPE).content(body));
    }

    private String id(String table, String code) {
        return jdbc.sql("select id from " + table + " where code = ? and deleted_at is null").param(code).query(String.class).single();
    }

    private static String code(String prefix) {
        return prefix + "_" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
    }
}
