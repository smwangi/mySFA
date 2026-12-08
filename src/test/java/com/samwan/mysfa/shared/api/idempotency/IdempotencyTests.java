package com.samwan.mysfa.shared.api.idempotency;

import static com.samwan.mysfa.shared.security.TestJwts.admin;
import static com.samwan.mysfa.shared.security.TestJwts.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.samwan.mysfa.TestcontainersConfiguration;
import com.samwan.mysfa.shared.security.Roles;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Idempotency-Key end to end: real filter chain, security and PostgreSQL. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class IdempotencyTests {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Test
    void retryReplaysTheFirstResponseWithoutRepeatingTheOperation() throws Exception {
        String name = unique("Coast");
        String key = UUID.randomUUID().toString();

        MvcResult first = mvc.perform(createRegion(name, key, admin()))
                .andExpect(status().isCreated())
                .andExpect(header().doesNotExist(IdempotencyFilter.REPLAYED_HEADER))
                .andReturn();

        mvc.perform(createRegion(name, key, admin()))
                .andExpect(status().isCreated())
                .andExpect(header().string(IdempotencyFilter.REPLAYED_HEADER, "true"))
                .andExpect(header().string("Location", first.getResponse().getHeader("Location")))
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .isEqualTo(first.getResponse().getContentAsString()));

        assertThat(regionsNamed(name)).isEqualTo(1);
    }

    @Test
    void reusingAKeyForADifferentRequestIs422() throws Exception {
        String key = UUID.randomUUID().toString();
        mvc.perform(createRegion(unique("Rift"), key, admin())).andExpect(status().isCreated());

        mvc.perform(createRegion(unique("Other"), key, admin()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("idempotency-key-reused"));
    }

    @Test
    void keysAreScopedPerCaller() throws Exception {
        String key = UUID.randomUUID().toString();
        String name = unique("Lake");
        mvc.perform(createRegion(name, key, admin())).andExpect(status().isCreated());

        mvc.perform(createRegion(name, key, as("admin-2", Roles.ADMIN)))
                .andExpect(status().isCreated())
                .andExpect(header().doesNotExist(IdempotencyFilter.REPLAYED_HEADER));

        assertThat(regionsNamed(name)).isEqualTo(2);
    }

    @Test
    void requestsWithoutAKeyAreNotDeduplicated() throws Exception {
        String name = unique("Plain");
        mvc.perform(createRegion(name, null, admin())).andExpect(status().isCreated());
        mvc.perform(createRegion(name, null, admin())).andExpect(status().isCreated());
        assertThat(regionsNamed(name)).isEqualTo(2);
    }

    @Test
    void rejectsOverlongKeys() throws Exception {
        mvc.perform(createRegion(unique("Long"), "k".repeat(256), admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("malformed-request"));
    }

    @Test
    void unauthenticatedRequestsAreRejectedBeforeAnyKeyIsStored() throws Exception {
        String key = UUID.randomUUID().toString();
        mvc.perform(post("/regions").header(IdempotencyFilter.HEADER, key)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        assertThat(jdbc.sql("select count(*) from idempotency_keys where idempotency_key = ?")
                .param(key).query(Long.class).single()).isZero();
    }

    private static MockHttpServletRequestBuilder createRegion(String name, String key, RequestPostProcessor caller) {
        MockHttpServletRequestBuilder request = post("/regions").with(caller)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"rName\":\"" + name + "\"}");
        return key == null ? request : request.header(IdempotencyFilter.HEADER, key);
    }

    private long regionsNamed(String name) {
        return jdbc.sql("select count(*) from regions where r_name = ?").param(name).query(Long.class).single();
    }

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
