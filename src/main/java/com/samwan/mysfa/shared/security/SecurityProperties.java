package com.samwan.mysfa.shared.security;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * mySFA security settings ({@code mysfa.security.*}).
 *
 * @param corsAllowedOrigins browser origins allowed to call the API (exact matches, no wildcards)
 */
@ConfigurationProperties("mysfa.security")
public record SecurityProperties(List<String> corsAllowedOrigins) {

    public SecurityProperties {
        corsAllowedOrigins = corsAllowedOrigins == null ? List.of() : List.copyOf(corsAllowedOrigins);
    }
}
