package com.samwan.mysfa.integrations.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.samwan.mysfa.integrations.application.IntegrationsProperties.Webhooks;
import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import java.net.InetAddress;
import java.net.URI;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

class WebhookUrlPolicyTest {

    final WebhookUrlPolicy strict = policy(false, false);

    @Test
    void acceptsPublicHttpsUrls() {
        assertThat(strict.check(" https://hooks.example.com/mysfa?tenant=1 ")).isEqualTo("https://hooks.example.com/mysfa?tenant=1");
        assertThat(strict.check("https://203.0.113.10/hook")).isEqualTo("https://203.0.113.10/hook");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "http://hooks.example.com/x", "ftp://hooks.example.com/x", "hooks.example.com/x", "https:///x",
            "https://user:pass@hooks.example.com/x", "https://hooks.example.com/x#frag", "https://exa mple.com",
            "https://localhost/x", "https://app.localhost/x", "https://printer.local/x", "https://metadata.google.internal/x",
            "https://127.0.0.1/x", "https://10.1.2.3/x", "https://172.16.0.1/x", "https://192.168.1.1/x",
            "https://169.254.169.254/latest/meta-data", "https://100.64.0.1/x", "https://0.0.0.0/x", "https://[::1]/x",
            "https://[fd00::1]/x", "https://[fe80::1]/x", "https://[::ffff:127.0.0.1]/x"})
    void refusesUrlsThatCouldReachInternalSystems(String url) {
        assertThatThrownBy(() -> strict.check(url)).isInstanceOf(BusinessRuleViolation.class)
                .extracting(e -> ((BusinessRuleViolation) e).code()).isEqualTo("webhook-url-not-allowed");
    }

    @Test
    void developmentSettingsAllowLocalReceivers() {
        assertThat(policy(true, true).check("http://localhost:9000/hook")).isEqualTo("http://localhost:9000/hook");
        assertThat(policy(true, true).refusal(URI.create("http://127.0.0.1:9000/hook"))).isNull();
    }

    @Test
    void refusesAtSendTimeWhenANameResolvesInternally() throws Exception {
        assertThat(strict.refusal(URI.create("https://localhost/hook")))
                .isEqualTo("Refused: receiver resolves to an internal address");
        assertThat(WebhookUrlPolicy.isInternal(InetAddress.getByName("8.8.8.8"))).isFalse();
        assertThat(WebhookUrlPolicy.isInternal(InetAddress.getByName("2001:4860:4860::8888"))).isFalse();
    }

    private static WebhookUrlPolicy policy(boolean allowHttp, boolean allowPrivate) {
        return new WebhookUrlPolicy(new IntegrationsProperties(null,
                new Webhooks(0, null, null, 0, null, null, allowHttp, allowPrivate, null, null)));
    }
}
