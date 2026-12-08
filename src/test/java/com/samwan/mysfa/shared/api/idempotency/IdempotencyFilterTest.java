package com.samwan.mysfa.shared.api.idempotency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import tools.jackson.databind.json.JsonMapper;

/** Edge cases of {@link IdempotencyFilter} that are hard to provoke end to end. */
class IdempotencyFilterTest {

    static final Instant NOW = Instant.parse("2026-12-08T10:00:00Z");

    IdempotencyStore store = mock(IdempotencyStore.class);
    IdempotencyFilter filter = new IdempotencyFilter(store, JsonMapper.builder().build(), Clock.fixed(NOW, ZoneOffset.UTC));
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/regions");
    MockHttpServletResponse response = new MockHttpServletResponse();

    @BeforeEach
    void authenticate() {
        var auth = new TestingAuthenticationToken("rep-1", null, List.of());
        auth.setAuthenticated(true);
        SecurityContextHolder.getContext().setAuthentication(auth);
        request.addHeader(IdempotencyFilter.HEADER, "key-1");
        request.setContent("{\"a\":1}".getBytes());
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void concurrentRetryWhileFirstIsRunningIs409() throws Exception {
        String sameRequest = hashOfThisRequest();
        when(store.tryClaim(any())).thenReturn(false);
        when(store.find("rep-1", "key-1")).thenReturn(Optional.of(stored(sameRequest, false, NOW.plusSeconds(60))));

        filter.doFilter(request, response, (req, res) -> { throw new AssertionError("must not run"); });

        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(response.getContentAsString()).contains("idempotency-key-in-use");
    }

    @Test
    void expiredKeyIsReclaimedAndTheRequestRuns() throws Exception {
        when(store.tryClaim(any())).thenReturn(false, true);
        when(store.find("rep-1", "key-1")).thenReturn(Optional.of(stored("old-hash", true, NOW.minusSeconds(1))));
        boolean[] ran = {false};

        filter.doFilter(request, response, (req, res) -> { ran[0] = true; ((jakarta.servlet.http.HttpServletResponse) res).setStatus(201); });

        assertThat(ran[0]).isTrue();
        verify(store).release("rep-1", "key-1");
        verify(store).complete(eq("rep-1"), eq("key-1"), eq(201), any(), any(), any());
    }

    @Test
    void serverErrorFreesTheKeyForRetry() throws Exception {
        when(store.tryClaim(any())).thenReturn(true);

        filter.doFilter(request, response, (req, res) -> ((jakarta.servlet.http.HttpServletResponse) res).setStatus(503));

        verify(store).release("rep-1", "key-1");
        verify(store, never()).complete(any(), any(), anyInt(), any(), any(), any());
    }

    @Test
    void exceptionFreesTheKeyAndPropagates() throws Exception {
        when(store.tryClaim(any())).thenReturn(true);
        FilterChain failing = (req, res) -> { throw new ServletException("boom"); };

        assertThatThrownBy(() -> filter.doFilter(request, response, failing)).isInstanceOf(ServletException.class);
        verify(store).release("rep-1", "key-1");
    }

    @Test
    void controllerStillReadsTheBodyAfterHashing() throws Exception {
        when(store.tryClaim(any())).thenReturn(true);
        String[] seen = {null};

        filter.doFilter(request, response, (req, res) -> seen[0] = new String(req.getInputStream().readAllBytes()));

        assertThat(seen[0]).isEqualTo("{\"a\":1}");
    }

    @Test
    void nonPostRequestsAreUntouched() throws Exception {
        MockHttpServletRequest put = new MockHttpServletRequest("PUT", "/regions/1");
        put.addHeader(IdempotencyFilter.HEADER, "key-1");
        filter.doFilter(put, response, (req, res) -> { });
        verify(store, never()).tryClaim(any());
    }

    private String hashOfThisRequest() throws Exception {
        var captor = org.mockito.ArgumentCaptor.forClass(IdempotencyStore.Claim.class);
        IdempotencyStore probe = mock(IdempotencyStore.class);
        when(probe.tryClaim(captor.capture())).thenReturn(true);
        MockHttpServletRequest copy = new MockHttpServletRequest("POST", "/regions");
        copy.addHeader(IdempotencyFilter.HEADER, "key-1");
        copy.setContent("{\"a\":1}".getBytes());
        new IdempotencyFilter(probe, JsonMapper.builder().build(), Clock.fixed(NOW, ZoneOffset.UTC))
                .doFilter(copy, new MockHttpServletResponse(), (req, res) -> { });
        return captor.getValue().requestHash();
    }

    private static IdempotencyStore.StoredRequest stored(String hash, boolean completed, Instant expiresAt) {
        return new IdempotencyStore.StoredRequest(hash, completed, 201, "application/json", null, new byte[0], expiresAt);
    }
}
