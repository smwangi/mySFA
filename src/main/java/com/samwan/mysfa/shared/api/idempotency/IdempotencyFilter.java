package com.samwan.mysfa.shared.api.idempotency;

import com.samwan.mysfa.shared.api.ProblemType;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.util.HexFormat;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StreamUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Makes {@code POST} requests that carry an {@code Idempotency-Key} header safe to retry
 * (ADR 0005). Registered by {@link IdempotencyConfig} to run after Spring Security, so keys are
 * scoped per authenticated caller.
 *
 * <ul>
 *   <li>First request with a key: processed normally; the response is stored (unless it is a
 *       5xx, which frees the key so the client can retry).</li>
 *   <li>Retry with the same key and body: the stored response is replayed with
 *       {@code Idempotent-Replayed: true}; the operation does not run again.</li>
 *   <li>Same key while the first request is still running: 409 {@code idempotency-key-in-use}.</li>
 *   <li>Same key with a different method, path or body: 422 {@code idempotency-key-reused}.</li>
 * </ul>
 */
public class IdempotencyFilter extends OncePerRequestFilter {

    public static final String HEADER = "Idempotency-Key";
    public static final String REPLAYED_HEADER = "Idempotent-Replayed";
    private static final int MAX_KEY_LENGTH = 255;

    private final IdempotencyStore store;
    private final JsonMapper json;
    private final Clock clock;

    IdempotencyFilter(IdempotencyStore store, JsonMapper json, Clock clock) {
        this.store = store;
        this.json = json;
        this.clock = clock;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equals(request.getMethod()) || request.getHeader(HEADER) == null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String caller = caller();
        if (caller == null) { // unauthenticated requests never reach a handler anyway
            chain.doFilter(request, response);
            return;
        }
        String key = request.getHeader(HEADER).trim();
        if (key.isEmpty() || key.length() > MAX_KEY_LENGTH) {
            writeProblem(response, ProblemType.MALFORMED_REQUEST,
                    HEADER + " must be between 1 and " + MAX_KEY_LENGTH + " characters.");
            return;
        }
        CachedBodyRequest cached = new CachedBodyRequest(request);
        String path = request.getRequestURI();
        String hash = sha256(request.getMethod(), path, cached.body);
        var claim = new IdempotencyStore.Claim(caller, key, request.getMethod(), path, hash);

        if (!store.tryClaim(claim)) {
            Optional<IdempotencyStore.StoredRequest> stored = store.find(caller, key);
            if (stored.isPresent() && stored.get().expiresAt().isAfter(clock.instant())) {
                replayOrReject(stored.get(), hash, response);
                return;
            }
            // The key expired (or was just released): start over with a fresh claim.
            stored.ifPresent(expired -> store.release(caller, key));
            if (!store.tryClaim(claim)) {
                writeProblem(response, ProblemType.IDEMPOTENCY_KEY_IN_USE, "A request with this key is in progress.");
                return;
            }
        }

        ContentCachingResponseWrapper wrapped = new ContentCachingResponseWrapper(response);
        try {
            chain.doFilter(cached, wrapped);
        } catch (IOException | ServletException | RuntimeException e) {
            store.release(caller, key);
            throw e;
        }
        if (wrapped.getStatus() >= 500) {
            store.release(caller, key);
        } else {
            store.complete(caller, key, new IdempotencyStore.StoredResponse(wrapped.getStatus(), wrapped.getContentType(),
                    wrapped.getHeader(HttpHeaders.LOCATION), wrapped.getHeader(HttpHeaders.ETAG), wrapped.getContentAsByteArray()));
        }
        wrapped.copyBodyToResponse();
    }

    private void replayOrReject(IdempotencyStore.StoredRequest stored, String hash, HttpServletResponse response)
            throws IOException {
        if (!stored.requestHash().equals(hash)) {
            writeProblem(response, ProblemType.IDEMPOTENCY_KEY_REUSED,
                    "This " + HEADER + " was already used for a different request.");
        } else if (!stored.completed()) {
            writeProblem(response, ProblemType.IDEMPOTENCY_KEY_IN_USE, "A request with this key is in progress.");
        } else {
            response.setStatus(stored.status());
            response.setHeader(REPLAYED_HEADER, "true");
            if (stored.contentType() != null) {
                response.setContentType(stored.contentType());
            }
            if (stored.location() != null) {
                response.setHeader(HttpHeaders.LOCATION, stored.location());
            }
            if (stored.etag() != null) {
                response.setHeader(HttpHeaders.ETAG, stored.etag());
            }
            if (stored.body() != null) {
                response.getOutputStream().write(stored.body());
            }
        }
    }

    private void writeProblem(HttpServletResponse response, ProblemType type, String detail) throws IOException {
        ProblemDetail problem = type.problem(detail);
        response.setStatus(type.status().value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        json.writeValue(response.getOutputStream(), problem);
    }

    private static String caller() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken ? null : auth.getName();
    }

    private static String sha256(String method, String path, byte[] body) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update((method + " " + path + "\n").getBytes(StandardCharsets.UTF_8));
            digest.update(body);
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Reads the body once up front so it can be hashed and still be read by the controller. */
    private static final class CachedBodyRequest extends HttpServletRequestWrapper {

        private final byte[] body;

        CachedBodyRequest(HttpServletRequest request) throws IOException {
            super(request);
            this.body = StreamUtils.copyToByteArray(request.getInputStream());
        }

        @Override
        public ServletInputStream getInputStream() {
            ByteArrayInputStream in = new ByteArrayInputStream(body);
            return new ServletInputStream() {
                @Override
                public boolean isFinished() {
                    return in.available() == 0;
                }

                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setReadListener(ReadListener listener) {
                    throw new UnsupportedOperationException();
                }

                @Override
                public int read() {
                    return in.read();
                }

                @Override
                public int read(byte[] b, int off, int len) {
                    return in.read(b, off, len);
                }
            };
        }

        @Override
        public java.io.BufferedReader getReader() {
            return new java.io.BufferedReader(new java.io.InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
        }
    }
}
