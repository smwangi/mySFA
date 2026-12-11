package com.samwan.mysfa.integrations.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;

class WebhookSignerTest {

    @Test
    void matchesTheStandardWebhooksReferenceVector() {
        // From the Standard Webhooks specification's test suite.
        String secret = "whsec_MfKQ9r8GKYqrTwjUPD8ILPZIo2LaLaSw";
        assertThat(WebhookSigner.signatures(List.of(secret), "msg_p5jXN8AQM9LWM0D4loKWxJek", 1614265330, "{\"test\": 2432232314}"))
                .isEqualTo("v1,g0hM9SsE+OTPJTGt/tmIKtSyZlE3uFJELVlNIOLJ1OE=");
    }

    @Test
    void newSecretsAreRandom32ByteKeys() {
        String secret = WebhookSigner.newSecret();
        assertThat(secret).startsWith("whsec_").isNotEqualTo(WebhookSigner.newSecret());
        assertThat(Base64.getDecoder().decode(secret.substring(6))).hasSize(32);
    }

    @Test
    void signsWithEverySecretGiven() {
        String a = WebhookSigner.newSecret();
        String b = WebhookSigner.newSecret();
        assertThat(WebhookSigner.signatures(List.of(a, b), "id", 1, "{}"))
                .isEqualTo("v1," + WebhookSigner.sign(a, "id", 1, "{}") + " v1," + WebhookSigner.sign(b, "id", 1, "{}"));
    }
}
