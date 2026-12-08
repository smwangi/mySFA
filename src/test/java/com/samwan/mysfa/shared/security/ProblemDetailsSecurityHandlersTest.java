package com.samwan.mysfa.shared.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import tools.jackson.databind.json.JsonMapper;

class ProblemDetailsSecurityHandlersTest {

    private final ProblemDetailsSecurityHandlers handlers = new ProblemDetailsSecurityHandlers(JsonMapper.builder().build());

    @Test
    void aDeactivatedAccountIsA401ThatSaysSo() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        handlers.commence(new MockHttpServletRequest("GET", "/api/v1/me"), response, new DisabledException("deactivated"));

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getHeader("WWW-Authenticate")).startsWith("Bearer");
        assertThat(response.getContentAsString()).contains("\"code\":\"unauthenticated\"", "account is disabled");
    }

    @Test
    void otherFailuresAskForAValidToken() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        handlers.commence(new MockHttpServletRequest("GET", "/api/v1/me"), response, new BadCredentialsException("bad"));

        assertThat(response.getContentAsString()).contains("A valid bearer access token is required.");
    }
}
