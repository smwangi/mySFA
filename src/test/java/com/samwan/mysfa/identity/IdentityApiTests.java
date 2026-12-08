package com.samwan.mysfa.identity;

import static com.samwan.mysfa.shared.security.TestJwts.admin;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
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
import com.samwan.mysfa.shared.security.Permission;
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
import org.springframework.security.authentication.DisabledException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Identity and access end to end (ADR 0010): sign-in linking, group permissions on top of roles,
 * deactivation, escalation guard and navigation. People authenticate through the application's
 * real authority converter.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class IdentityApiTests {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ApiAuthoritiesConverter authorities;

    // ----- sign-in

    @Test
    void firstSignInCreatesAProfileWithoutGroups() throws Exception {
        Person rep = newPerson(Roles.SALES_REP);
        mvc.perform(get("/api/v1/me").with(rep.jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profile.email").value(rep.email()))
                .andExpect(jsonPath("$.profile.firstName").value("Test"))
                .andExpect(jsonPath("$.profile.signedIn").value(true))
                .andExpect(jsonPath("$.roles", contains(Roles.SALES_REP)))
                .andExpect(jsonPath("$.groups", empty()))
                .andExpect(jsonPath("$.permissions", empty()));
        assertThat(jdbc.sql("select count(*) from users where subject = ?").param(rep.subject()).query(Long.class).single())
                .isEqualTo(1);
    }

    @Test
    void preRegisteredUsersAreLinkedOnFirstSignIn() throws Exception {
        Person rep = newPerson(Roles.SALES_REP);
        String id = JsonPath.read(register("{\"email\":\"" + rep.email().toUpperCase() + "\",\"firstName\":\"Ana\",\"lastName\":\"Rep\","
                        + "\"groupIds\":[\"" + groupId("SALES_REPS") + "\"]}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(rep.email()))
                .andExpect(jsonPath("$.signedIn").value(false))
                .andReturn().getResponse().getContentAsString(), "$.id");

        mvc.perform(get("/api/v1/me").with(rep.jwt()))
                .andExpect(jsonPath("$.profile.id").value(id))
                .andExpect(jsonPath("$.profile.firstName").value("Ana"))
                .andExpect(jsonPath("$.profile.signedIn").value(true))
                .andExpect(jsonPath("$.groups[*].code", hasItem("SALES_REPS")));
    }

    @Test
    void anUnverifiedEmailCannotClaimAProfile() throws Exception {
        String email = uniqueEmail();
        register("{\"email\":\"" + email + "\",\"firstName\":\"Victim\"}").andExpect(status().isCreated());
        RequestPostProcessor impostor = jwt().jwt(t -> t.subject(UUID.randomUUID().toString())
                        .claim("email", email).claim("email_verified", false).claim("roles", List.of(Roles.SALES_REP)))
                .authorities(authorities);

        mvc.perform(get("/api/v1/me").with(impostor))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.rule").value("no-profile"));
        assertThat(jdbc.sql("select subject from users where email = ?").param(email).query(String.class).optional()).isEmpty();
    }

    @Test
    void machineClientsHaveNoProfile() throws Exception {
        mvc.perform(get("/api/v1/me").with(TestJwts.integration())).andExpect(status().isForbidden());
    }

    // ----- permissions and status

    @Test
    void groupPermissionsExtendWhatRolesAllow() throws Exception {
        Person rep = newPerson(Roles.SALES_REP);
        String industry = "{\"code\":\"" + uniqueCode("DRONES") + "\",\"name\":\"Drones\"}";
        mvc.perform(post("/api/v1/industries").with(rep.jwt()).contentType(MediaType.APPLICATION_JSON).content(industry))
                .andExpect(status().isForbidden());

        String editors = createGroup("{\"code\":\"" + uniqueCode("EDITORS") + "\",\"name\":\"Editors\",\"permissions\":[\"REFERENCE_DATA_MANAGE\"]}");
        patchUser(admin(), profileId(rep), "{\"groupIds\":[\"" + editors + "\"]}").andExpect(status().isOk());

        mvc.perform(get("/api/v1/me").with(rep.jwt())).andExpect(jsonPath("$.permissions", contains("REFERENCE_DATA_MANAGE")));
        mvc.perform(post("/api/v1/industries").with(rep.jwt()).contentType(MediaType.APPLICATION_JSON).content(industry))
                .andExpect(status().isCreated());

        // Deactivating the group takes the permission away again.
        patchResource(admin(), "/api/v1/user-groups/" + editors, "{\"active\":false}").andExpect(status().isOk());
        mvc.perform(post("/api/v1/industries").with(rep.jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + uniqueCode("BOATS") + "\",\"name\":\"Boats\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void deactivatedUsersAreRefused() throws Exception {
        Person rep = newPerson(Roles.SALES_REP);
        patchUser(admin(), profileId(rep), "{\"active\":false}").andExpect(status().isOk());

        // MockMvc applies the authority converter while building the request, so the rejection
        // surfaces here; over HTTP it becomes a 401 problem (ProblemDetailsSecurityHandlersTest).
        assertThatThrownBy(() -> mvc.perform(get("/api/v1/me").with(rep.jwt())))
                .isInstanceOf(DisabledException.class);

        patchUser(admin(), profileId(rep, false), "{\"active\":true}").andExpect(status().isOk());
        mvc.perform(get("/api/v1/me").with(rep.jwt())).andExpect(status().isOk());
    }

    @Test
    void onlyHoldersMayGrantAPermission() throws Exception {
        Person userAdmin = newPerson(Roles.SALES_MANAGER);
        String managers = createGroup("{\"code\":\"" + uniqueCode("USER_ADMINS") + "\",\"name\":\"User admins\",\"permissions\":[\"USERS_MANAGE\"]}");
        patchUser(admin(), profileId(userAdmin), "{\"groupIds\":[\"" + managers + "\"]}").andExpect(status().isOk());

        mvc.perform(get("/api/v1/users").with(userAdmin.jwt())).andExpect(status().isOk());
        mvc.perform(post("/api/v1/user-groups").with(userAdmin.jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + uniqueCode("SNEAKY") + "\",\"name\":\"Sneaky\",\"permissions\":[\"REFERENCE_DATA_MANAGE\"]}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/user-groups").with(userAdmin.jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + uniqueCode("HELPDESK") + "\",\"name\":\"Helpdesk\",\"permissions\":[\"USERS_MANAGE\"]}"))
                .andExpect(status().isCreated());
        // Nor may they put someone in a group that grants more than they hold.
        Person other = newPerson(Roles.SALES_REP);
        patchUser(userAdmin.jwt(), profileId(other), "{\"groupIds\":[\"" + groupId("ADMINISTRATORS") + "\"]}")
                .andExpect(status().isForbidden());
    }

    @Test
    void reposCannotManageUsers() throws Exception {
        Person rep = newPerson(Roles.SALES_REP);
        mvc.perform(get("/api/v1/users").with(rep.jwt())).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/permissions").with(rep.jwt())).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/permissions").with(admin())).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(Permission.values().length)));
    }

    // ----- navigation

    @Test
    void navigationFollowsGroupsAndCountry() throws Exception {
        Person rep = newPerson(Roles.SALES_REP);
        mvc.perform(get("/api/v1/me/navigation").with(rep.jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("DASHBOARD"))
                .andExpect(jsonPath("$[*].code", hasItem("CUSTOMERS")))
                .andExpect(jsonPath("$[*].code", not(hasItem("ADMINISTRATION"))))
                .andExpect(jsonPath("$[?(@.code == 'CUSTOMERS')].menus[*].code", hasItem("ACCOUNTS")));

        Person boss = newPerson(Roles.ADMIN);
        mvc.perform(get("/api/v1/me/navigation").with(boss.jwt())).andExpect(jsonPath("$[*].code", hasItem("ADMINISTRATION")));

        // A module only for Kenya, with a menu only for sales managers.
        String kenya = referenceId("countries", "KE");
        String code = uniqueCode("MPESA");
        String module = JsonPath.read(mvc.perform(post("/api/v1/navigation/modules").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + code + "\",\"name\":\"M-Pesa\",\"icon\":\"wallet\",\"path\":\"/mpesa\",\"position\":9,\"countryId\":\"" + kenya + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
        mvc.perform(post("/api/v1/navigation/menus").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moduleId\":\"" + module + "\",\"code\":\"PAYMENTS\",\"name\":\"Payments\",\"path\":\"/mpesa/payments\",\"position\":1}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/v1/navigation/menus").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moduleId\":\"" + module + "\",\"code\":\"RECONCILE\",\"name\":\"Reconcile\",\"path\":\"/mpesa/reconcile\",\"position\":2,"
                                + "\"visibleToGroupIds\":[\"" + groupId("SALES_MANAGERS") + "\"]}"))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/v1/me/navigation").with(rep.jwt())).andExpect(jsonPath("$[*].code", not(hasItem(code))));
        patchUser(admin(), profileId(rep), "{\"countryId\":\"" + kenya + "\"}").andExpect(status().isOk());
        mvc.perform(get("/api/v1/me/navigation").with(rep.jwt()))
                .andExpect(jsonPath("$[?(@.code == '" + code + "')].menus[*].code", hasItem("PAYMENTS")))
                .andExpect(jsonPath("$[?(@.code == '" + code + "')].menus[*].code", not(hasItem("RECONCILE"))));

        mvc.perform(delete("/api/v1/navigation/modules/" + module).with(admin()).header(HttpHeaders.IF_MATCH, "*"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.rule").value("module-has-menus"));
    }

    // ----- directory rules

    @Test
    void registrationChecksReferences() throws Exception {
        register("{\"email\":\"" + uniqueEmail() + "\",\"firstName\":\"X\",\"departmentId\":\"" + UUID.randomUUID() + "\"}")
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.rule").value("unknown-department"));

        String coast = JsonPath.read(mvc.perform(post("/api/v1/regions").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"countryId\":\"" + referenceId("countries", "KE") + "\",\"code\":\"" + uniqueCode("COAST") + "\",\"name\":\"Coast\"}"))
                .andReturn().getResponse().getContentAsString(), "$.id");
        register("{\"email\":\"" + uniqueEmail() + "\",\"firstName\":\"X\",\"countryId\":\"" + referenceId("countries", "UG")
                        + "\",\"regionId\":\"" + coast + "\"}")
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.rule").value("region-not-in-country"));
        register("{\"email\":\"" + uniqueEmail() + "\",\"firstName\":\"X\",\"countryId\":\"" + referenceId("countries", "KE")
                        + "\",\"regionId\":\"" + coast + "\",\"departmentId\":\"" + referenceId("departments", "SALES") + "\"}")
                .andExpect(status().isCreated());

        String email = uniqueEmail();
        register("{\"email\":\"" + email + "\",\"firstName\":\"X\"}").andExpect(status().isCreated());
        register("{\"email\":\"" + email + "\",\"firstName\":\"Y\"}").andExpect(status().isConflict());
        register("{\"email\":\"not-an-email\",\"firstName\":\"Y\"}").andExpect(status().isBadRequest());
    }

    @Test
    void managementChainsCannotLoop() throws Exception {
        String a = registeredId();
        String b = registeredId();
        patchUser(admin(), a, "{\"managerId\":\"" + b + "\"}").andExpect(status().isOk());
        patchUser(admin(), b, "{\"managerId\":\"" + a + "\"}")
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.rule").value("manager-cycle"));
        patchUser(admin(), b, "{\"managerId\":\"" + UUID.randomUUID() + "\"}")
                .andExpect(jsonPath("$.rule").value("unknown-manager"));
    }

    @Test
    void signedInUsersAreDeactivatedNotDeleted() throws Exception {
        String unused = registeredId();
        mvc.perform(delete("/api/v1/users/" + unused).with(admin()).header(HttpHeaders.IF_MATCH, "\"0\"")).andExpect(status().isNoContent());

        Person rep = newPerson(Roles.SALES_REP);
        String id = profileId(rep);
        mvc.perform(delete("/api/v1/users/" + id).with(admin()).header(HttpHeaders.IF_MATCH, "*"))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.rule").value("user-has-signed-in"));
        patchUser(admin(), id, "{\"email\":\"" + uniqueEmail() + "\"}")
                .andExpect(jsonPath("$.rule").value("email-managed-by-identity-provider"));
    }

    @Test
    void usersEditTheirOwnContactDetails() throws Exception {
        Person rep = newPerson(Roles.SALES_REP);
        String etag = mvc.perform(get("/api/v1/me").with(rep.jwt())).andReturn().getResponse().getHeader(HttpHeaders.ETAG);
        mvc.perform(patch("/api/v1/me").with(rep.jwt()).header(HttpHeaders.IF_MATCH, etag)
                        .contentType(JsonMergePatch.MEDIA_TYPE).content("{\"phone\":\"+254 712 345678\",\"activityAlerts\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profile.phone").value("+254 712 345678"))
                .andExpect(jsonPath("$.profile.activityAlerts").value(false));
        mvc.perform(patch("/api/v1/me").with(rep.jwt()).header(HttpHeaders.IF_MATCH, "*")
                        .contentType(JsonMergePatch.MEDIA_TYPE).content("{\"active\":true}"))
                .andExpect(status().isBadRequest());
    }

    // ----- helpers

    record Person(String subject, String email, RequestPostProcessor jwt) {}

    private Person newPerson(String... roles) {
        String subject = UUID.randomUUID().toString();
        String email = uniqueEmail();
        return new Person(subject, email, TestJwts.person(authorities, subject, email, roles));
    }

    private String profileId(Person person, boolean viaApi) throws Exception {
        return viaApi ? profileId(person)
                : jdbc.sql("select id from users where subject = ?").param(person.subject()).query(String.class).single();
    }

    private String profileId(Person person) throws Exception {
        return JsonPath.read(mvc.perform(get("/api/v1/me").with(person.jwt())).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.profile.id");
    }

    private ResultActions register(String body) throws Exception {
        return mvc.perform(post("/api/v1/users").with(admin()).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String registeredId() throws Exception {
        return JsonPath.read(register("{\"email\":\"" + uniqueEmail() + "\",\"firstName\":\"X\"}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
    }

    private String createGroup(String body) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/user-groups").with(admin()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }

    private ResultActions patchUser(RequestPostProcessor caller, String id, String body) throws Exception {
        return patchResource(caller, "/api/v1/users/" + id, body);
    }

    private ResultActions patchResource(RequestPostProcessor caller, String path, String body) throws Exception {
        String etag = mvc.perform(get(path).with(admin())).andReturn().getResponse().getHeader(HttpHeaders.ETAG);
        return mvc.perform(patch(path).with(caller)
                .header(HttpHeaders.IF_MATCH, etag).contentType(JsonMergePatch.MEDIA_TYPE).content(body));
    }

    private String groupId(String code) {
        return jdbc.sql("select id from user_groups where code = ?").param(code).query(String.class).single();
    }

    private String referenceId(String table, String code) {
        return jdbc.sql("select id from " + table + " where code = ? and deleted_at is null").param(code).query(String.class).single();
    }

    private static String uniqueEmail() {
        return "user-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
    }

    private static String uniqueCode(String prefix) {
        return prefix + "_" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(java.util.Locale.ROOT);
    }
}
