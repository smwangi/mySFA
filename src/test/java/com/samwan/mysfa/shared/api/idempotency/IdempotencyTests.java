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
        String name = unique("COAST");
        String key = UUID.randomUUID().toString();

        MvcResult first = mvc.perform(createIndustry(name, key, admin()))
                .andExpect(status().isCreated())
                .andExpect(header().doesNotExist(IdempotencyFilter.REPLAYED_HEADER))
                .andReturn();

        mvc.perform(createIndustry(name, key, admin()))
                .andExpect(status().isCreated())
                .andExpect(header().string(IdempotencyFilter.REPLAYED_HEADER, "true"))
                .andExpect(header().string("Location", first.getResponse().getHeader("Location")))
                .andExpect(header().string("ETag", first.getResponse().getHeader("ETag")))
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .isEqualTo(first.getResponse().getContentAsString()));

        assertThat(industriesWithCode(name)).isEqualTo(1);
    }

    @Test
    void reusingAKeyForADifferentRequestIs422() throws Exception {
        String key = UUID.randomUUID().toString();
        mvc.perform(createIndustry(unique("RIFT"), key, admin())).andExpect(status().isCreated());

        mvc.perform(createIndustry(unique("OTHER"), key, admin()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("idempotency-key-reused"));
    }

    @Test
    void keysAreScopedPerCaller() throws Exception {
        String key = UUID.randomUUID().toString();
        String first = unique("LAKE");
        String second = unique("LAKE");
        mvc.perform(createIndustry(first, key, admin())).andExpect(status().isCreated());

        // Same key, different caller: not a reuse, so the request runs normally.
        mvc.perform(createIndustry(second, key, as("admin-2", Roles.ADMIN)))
                .andExpect(status().isCreated())
                .andExpect(header().doesNotExist(IdempotencyFilter.REPLAYED_HEADER));

        assertThat(industriesWithCode(first) + industriesWithCode(second)).isEqualTo(2);
    }

    @Test
    void requestsWithoutAKeyAreNotDeduplicated() throws Exception {
        String name = unique("PLAIN");
        mvc.perform(createIndustry(name, null, admin())).andExpect(status().isCreated());
        // Without a key the retry runs again, and is rejected as a duplicate code.
        mvc.perform(createIndustry(name, null, admin())).andExpect(status().isConflict());
        assertThat(industriesWithCode(name)).isEqualTo(1);
    }

    @Test
    void rejectsOverlongKeys() throws Exception {
        mvc.perform(createIndustry(unique("LONG"), "k".repeat(256), admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("malformed-request"));
    }

    @Test
    void unauthenticatedRequestsAreRejectedBeforeAnyKeyIsStored() throws Exception {
        String key = UUID.randomUUID().toString();
        mvc.perform(post("/api/v1/industries").header(IdempotencyFilter.HEADER, key)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        assertThat(jdbc.sql("select count(*) from idempotency_keys where idempotency_key = ?")
                .param(key).query(Long.class).single()).isZero();
    }

    private static MockHttpServletRequestBuilder createIndustry(String code, String key, RequestPostProcessor caller) {
        MockHttpServletRequestBuilder request = post("/api/v1/industries").with(caller)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"" + code + "\",\"name\":\"Industry " + code + "\"}");
        return key == null ? request : request.header(IdempotencyFilter.HEADER, key);
    }

    private long industriesWithCode(String code) {
        return jdbc.sql("select count(*) from industries where code = ?").param(code).query(Long.class).single();
    }

    /** A unique, valid code such as {@code COAST_1A2B3C4D}. */
    private static String unique(String prefix) {
        return prefix + "_" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(java.util.Locale.ROOT);
    }
}
