package com.samwan.mysfa.reference;

import static com.samwan.mysfa.shared.security.TestJwts.admin;
import static com.samwan.mysfa.shared.security.TestJwts.rep;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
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
import java.util.Locale;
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
import org.springframework.test.web.servlet.MvcResult;

/** The reference data API end to end: security, Flyway schema and seeds, real PostgreSQL. */
@SpringBootTest(properties = "springdoc.api-docs.enabled=true")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ReferenceDataApiTests {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Test
    void seedsTheStandardLists() throws Exception {
        mvc.perform(get("/api/v1/countries").param("limit", "100").with(rep()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(100)))
                .andExpect(jsonPath("$.nextCursor", not(nullValue())));
        assertThat(jdbc.sql("select count(*) from countries").query(Long.class).single()).isGreaterThanOrEqualTo(249);

        mvc.perform(get("/api/v1/sales-stages").with(rep()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].code").value("PROSPECTING"))
                .andExpect(jsonPath("$.items[?(@.code == 'CLOSED_WON')].outcome").value(hasItem("WON")))
                .andExpect(jsonPath("$.items[?(@.code == 'CLOSED_WON')].probability").value(hasItem(100)));
    }

    @Test
    void itemLifecycle() throws Exception {
        String code = uniqueCode("MINING");

        MvcResult created = mvc.perform(post("/api/v1/industries").with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + code + "\",\"name\":\"Mining\",\"description\":\"Extractive\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.ETAG, "\"0\""))
                .andExpect(header().string(HttpHeaders.LOCATION, containsString("/api/v1/industries/")))
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.active").value(true))
                .andReturn();
        String location = created.getResponse().getHeader(HttpHeaders.LOCATION);
        String id = JsonPath.read(created.getResponse().getContentAsString(), "$.id");
        assertThat(UUID.fromString(id).version()).isEqualTo(7);
        assertThat(jdbc.sql("select created_by from industries where id = ?::uuid").param(id).query(String.class).single())
                .isEqualTo("admin-1");

        mvc.perform(get(location).with(rep()))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"0\""))
                .andExpect(jsonPath("$.name").value("Mining"));

        // Retire it and drop the description in one merge patch.
        mvc.perform(patch(location).with(admin()).header(HttpHeaders.IF_MATCH, "\"0\"")
                        .contentType(JsonMergePatch.MEDIA_TYPE).content("{\"active\":false,\"description\":null}"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"1\""))
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.description").value(nullValue()))
                .andExpect(jsonPath("$.name").value("Mining"));

        // The first ETag is now stale.
        mvc.perform(patch(location).with(admin()).header(HttpHeaders.IF_MATCH, "\"0\"")
                        .contentType(JsonMergePatch.MEDIA_TYPE).content("{\"name\":\"Lost update\"}"))
                .andExpect(status().isPreconditionFailed());

        mvc.perform(get("/api/v1/industries").param("active", "false").param("limit", "100").with(rep()))
                .andExpect(jsonPath("$.items[*].code", hasItem(code)));

        mvc.perform(delete(location).with(admin())).andExpect(status().isPreconditionRequired());
        mvc.perform(delete(location).with(admin()).header(HttpHeaders.IF_MATCH, "\"1\"")).andExpect(status().isNoContent());
        mvc.perform(get(location).with(admin())).andExpect(status().isNotFound());
        assertThat(jdbc.sql("select count(*) from industries where id = ?::uuid and deleted_at is not null")
                .param(id).query(Long.class).single()).isEqualTo(1);

        // A deleted item's code can be used again.
        mvc.perform(post("/api/v1/industries").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + code + "\",\"name\":\"Mining again\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void codesAreUniquePerList() throws Exception {
        mvc.perform(post("/api/v1/industries").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"RETAIL\",\"name\":\"Retail again\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Industry with code RETAIL already exists."));
        // Another list may use the same code.
        mvc.perform(post("/api/v1/product-categories").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + uniqueCode("RETAIL") + "\",\"name\":\"Retail\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void paginationWalksTheWholeList() throws Exception {
        int seen = 0;
        String cursor = null;
        do {
            var request = get("/api/v1/industries").param("limit", "5").with(rep());
            if (cursor != null) {
                request.param("cursor", cursor);
            }
            String body = mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            seen += JsonPath.<Integer>read(body, "$.items.length()");
            cursor = JsonPath.read(body, "$.nextCursor");
        } while (cursor != null);
        assertThat((long) seen).isEqualTo(jdbc.sql("select count(*) from industries where deleted_at is null").query(Long.class).single());
    }

    @Test
    void regionsBelongToACountry() throws Exception {
        String kenya = countryId("KE");
        String code = uniqueCode("COAST");

        mvc.perform(post("/api/v1/regions").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"countryId\":\"" + kenya + "\",\"code\":\"" + code + "\",\"name\":\"Coast\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.countryId").value(kenya));

        // Same code in the same country clashes; in another country it does not.
        mvc.perform(post("/api/v1/regions").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"countryId\":\"" + kenya + "\",\"code\":\"" + code + "\",\"name\":\"Coast 2\"}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/v1/regions").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"countryId\":\"" + countryId("TZ") + "\",\"code\":\"" + code + "\",\"name\":\"Coast\"}"))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/v1/regions").param("countryId", kenya).param("limit", "100").with(rep()))
                .andExpect(jsonPath("$.items[*].countryId", not(hasItem(countryId("TZ")))))
                .andExpect(jsonPath("$.items[*].code", hasItem(code)));

        mvc.perform(post("/api/v1/regions").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"countryId\":\"" + UUID.randomUUID() + "\",\"code\":\"NOWHERE\",\"name\":\"Nowhere\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.rule").value("unknown-country"));
    }

    @Test
    void countriesCanBeRenamedButNotCreated() throws Exception {
        mvc.perform(post("/api/v1/countries").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"XX\",\"name\":\"Nowhere\"}"))
                .andExpect(status().isMethodNotAllowed());

        String ug = "/api/v1/countries/" + countryId("UG");
        String etag = mvc.perform(get(ug).with(admin())).andReturn().getResponse().getHeader(HttpHeaders.ETAG);
        mvc.perform(patch(ug).with(admin()).header(HttpHeaders.IF_MATCH, etag)
                        .contentType(JsonMergePatch.MEDIA_TYPE).content("{\"name\":\"Republic of Uganda\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Republic of Uganda"))
                .andExpect(jsonPath("$.code").value("UG"));
    }

    @Test
    void closingStagesKeepTheirProbability() throws Exception {
        String won = "/api/v1/sales-stages/" + jdbc.sql("select id from sales_stages where code = 'CLOSED_WON'")
                .query(String.class).single();
        mvc.perform(patch(won).with(admin()).header(HttpHeaders.IF_MATCH, "*")
                        .contentType(JsonMergePatch.MEDIA_TYPE).content("{\"probability\":90}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.rule").value("stage-probability-fixed"));
        mvc.perform(patch(won).with(admin()).header(HttpHeaders.IF_MATCH, "*")
                        .contentType(JsonMergePatch.MEDIA_TYPE).content("{\"outcome\":\"LOST\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void onlyAdminsChangeReferenceData() throws Exception {
        mvc.perform(post("/api/v1/visit-modes").with(rep()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"DRONE\",\"name\":\"Drone\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/visit-modes")).andExpect(status().isUnauthorized());
    }

    @Test
    void everyListIsDocumented() throws Exception {
        String spec = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        for (String list : new String[] {"account-ratings", "account-types", "activity-types", "contact-types", "countries",
                "departments", "industries", "lead-sources", "opportunity-types", "product-categories", "regions",
                "sales-stages", "visit-modes"}) {
            assertThat(spec).as(list).contains("\"/api/v1/" + list + "\"");
        }
        // Inherited endpoints still get concrete request and response schemas.
        assertThat(spec).contains("CreateReferenceItemRequest", "CursorPageReferenceItemResponse", "application/merge-patch+json");
    }

    private String countryId(String code) {
        return jdbc.sql("select id from countries where code = ?").param(code).query(String.class).single();
    }

    private static String uniqueCode(String prefix) {
        return prefix + "_" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
    }
}
