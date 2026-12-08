package com.samwan.mysfa.catalog;

import static com.samwan.mysfa.shared.security.TestJwts.admin;
import static com.samwan.mysfa.shared.security.TestJwts.integration;
import static com.samwan.mysfa.shared.security.TestJwts.rep;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.samwan.mysfa.TestcontainersConfiguration;
import com.samwan.mysfa.shared.api.JsonMergePatch;
import com.samwan.mysfa.shared.domain.Money;
import com.samwan.mysfa.shared.security.ApiAuthoritiesConverter;
import com.samwan.mysfa.shared.security.Roles;
import com.samwan.mysfa.shared.security.TestJwts;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** The product catalog end to end (ADR 0012). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class CatalogApiTests {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ApiAuthoritiesConverter authorities;

    @Autowired
    ProductCatalog catalog;

    @Test
    void productLifecycle() throws Exception {
        String category = createCategory();
        String manager = signedInUserId(Roles.SALES_MANAGER);
        String sku = "SFA-" + unique();

        String product = create(admin(), "{\"sku\":\"" + sku + "\",\"name\":\"SFA Pro\",\"description\":\"Field sales suite\","
                        + "\"categoryId\":\"" + category + "\",\"managerId\":\"" + manager + "\",\"ownerId\":\"" + manager + "\","
                        + "\"launchDate\":\"2027-01-15\",\"listPrice\":{\"amount\":\"1500\",\"currency\":\"KES\"}}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.listPrice.amount").value("1500.00"))
                .andExpect(jsonPath("$.listPrice.currency").value("KES"))
                .andExpect(jsonPath("$.launchDate").value("2027-01-15"))
                .andReturn().getResponse().getHeader(HttpHeaders.LOCATION);

        // Everyone reads the catalog.
        mvc.perform(get(product).with(rep())).andExpect(status().isOk());
        mvc.perform(get(product).with(integration())).andExpect(status().isOk());
        mvc.perform(get("/api/v1/products").param("name", "sfa pro").param("categoryId", category).with(rep()))
                .andExpect(jsonPath("$.items[*].sku", contains(sku)));

        // Reprice and retire.
        mvc.perform(patch(product).with(admin()).header(HttpHeaders.IF_MATCH, "\"0\"").contentType(JsonMergePatch.MEDIA_TYPE)
                        .content("{\"listPrice\":{\"amount\":\"1750.5\"},\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.listPrice.amount").value("1750.50"))
                .andExpect(jsonPath("$.active").value(false));

        UUID id = UUID.fromString(product.substring(product.lastIndexOf('/') + 1));
        assertThat(catalog.find(id)).hasValueSatisfying(p -> {
            assertThat(p.active()).isFalse();
            assertThat(p.listPrice()).isEqualTo(Money.of("1750.50", "KES"));
        });

        mvc.perform(delete(product).with(admin()).header(HttpHeaders.IF_MATCH, "\"1\"")).andExpect(status().isNoContent());
        mvc.perform(get(product).with(rep())).andExpect(status().isNotFound());
        assertThat(catalog.find(id)).isEmpty();
        // A deleted product's SKU is free again.
        create(admin(), "{\"sku\":\"" + sku + "\",\"name\":\"SFA Pro 2\"}").andExpect(status().isCreated());
    }

    @Test
    void onlyAdminsAndCatalogManagersChangeIt() throws Exception {
        create(rep(), "{\"name\":\"Nope\"}").andExpect(status().isForbidden());

        String subject = UUID.randomUUID().toString();
        RequestPostProcessor productLead = TestJwts.person(authorities, subject, "lead-" + unique() + "@example.com", Roles.SALES_MANAGER);
        String userId = JsonPath.read(mvc.perform(get("/api/v1/me").with(productLead)).andReturn().getResponse().getContentAsString(), "$.profile.id");
        String group = JsonPath.read(mvc.perform(post("/api/v1/user-groups").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"PRODUCT_" + unique() + "\",\"name\":\"Product team\",\"permissions\":[\"CATALOG_MANAGE\"]}"))
                .andReturn().getResponse().getContentAsString(), "$.id");
        String etag = mvc.perform(get("/api/v1/users/" + userId).with(admin())).andReturn().getResponse().getHeader(HttpHeaders.ETAG);
        mvc.perform(patch("/api/v1/users/" + userId).with(admin()).header(HttpHeaders.IF_MATCH, etag)
                        .contentType(JsonMergePatch.MEDIA_TYPE).content("{\"groupIds\":[\"" + group + "\"]}"))
                .andExpect(status().isOk());

        create(productLead, "{\"name\":\"Allowed\"}").andExpect(status().isCreated());
    }

    @Test
    void rules() throws Exception {
        String sku = "DUP-" + unique();
        create(admin(), "{\"sku\":\"" + sku + "\",\"name\":\"A\"}").andExpect(status().isCreated());
        create(admin(), "{\"sku\":\"" + sku + "\",\"name\":\"B\"}").andExpect(status().isConflict());
        create(admin(), "{\"name\":\"X\",\"categoryId\":\"" + UUID.randomUUID() + "\"}")
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.rule").value("unknown-product-category"));
        create(admin(), "{\"name\":\"X\",\"managerId\":\"" + UUID.randomUUID() + "\"}")
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.rule").value("unknown-manager"));
        create(admin(), "{\"name\":\"X\",\"listPrice\":{\"amount\":\"-1\",\"currency\":\"KES\"}}").andExpect(status().isBadRequest());
        create(admin(), "{\"name\":\"X\",\"listPrice\":{\"amount\":\"1.23456\",\"currency\":\"KES\"}}").andExpect(status().isBadRequest());
        create(admin(), "{\"name\":\"X\",\"listPrice\":{\"amount\":\"1\",\"currency\":\"XYZ\"}}").andExpect(status().isBadRequest());
        create(admin(), "{\"name\":\"X\",\"sku\":\"has space\"}").andExpect(status().isBadRequest());
    }

    private ResultActions create(RequestPostProcessor caller, String body) throws Exception {
        return mvc.perform(post("/api/v1/products").with(caller).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String createCategory() throws Exception {
        return JsonPath.read(mvc.perform(post("/api/v1/product-categories").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"SOFTWARE_" + unique() + "\",\"name\":\"Software\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
    }

    private String signedInUserId(String role) throws Exception {
        RequestPostProcessor person = TestJwts.person(authorities, UUID.randomUUID().toString(), "u-" + unique() + "@example.com", role);
        return JsonPath.read(mvc.perform(get("/api/v1/me").with(person)).andReturn().getResponse().getContentAsString(), "$.profile.id");
    }

    private static String unique() {
        return UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
    }
}
