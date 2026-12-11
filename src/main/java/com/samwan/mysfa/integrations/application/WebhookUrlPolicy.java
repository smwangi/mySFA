package com.samwan.mysfa.integrations.application;

import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * Where deliveries may go. mySFA posts to these URLs from inside its own network, so a receiver
 * must not point back at it (server-side request forgery): only https, and no loopback, private,
 * link-local or other internal addresses, unless development settings allow them.
 *
 * <p>The address is checked when the URL is saved (if it is a literal IP) and again before every
 * attempt, after resolving the host name. A name that changes address between that check and the
 * connection (DNS rebinding) is not caught; production deployments should also send outbound
 * traffic through an egress proxy or firewall that blocks internal ranges.
 */
@Component
class WebhookUrlPolicy {

    private final IntegrationsProperties.Webhooks settings;

    WebhookUrlPolicy(IntegrationsProperties properties) {
        this.settings = properties.webhooks();
    }

    /** @return the URL, normalised; or a {@code webhook-url-not-allowed} violation */
    String check(String url) {
        URI uri;
        try {
            uri = new URI(url == null ? "" : url.strip());
        } catch (URISyntaxException e) {
            throw notAllowed("The URL is not valid.");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("https") && !(scheme.equals("http") && settings.allowHttp())) {
            throw notAllowed(settings.allowHttp() ? "The URL must use https or http." : "The URL must use https.");
        }
        if (uri.getHost() == null || uri.getHost().isBlank()) {
            throw notAllowed("The URL must name a host.");
        }
        if (uri.getRawUserInfo() != null) {
            throw notAllowed("The URL must not contain a user name or password; authenticate with the signature.");
        }
        if (uri.getRawFragment() != null) {
            throw notAllowed("The URL must not have a fragment (#...).");
        }
        if (!settings.allowPrivateNetworks()) {
            String host = uri.getHost().toLowerCase(Locale.ROOT);
            if (host.equals("localhost") || host.endsWith(".localhost") || host.endsWith(".local") || host.endsWith(".internal")) {
                throw notAllowed("The URL must not point at an internal host.");
            }
            if (isIpLiteral(host)) {
                try {
                    if (isInternal(InetAddress.getByName(stripBrackets(host)))) {
                        throw notAllowed("The URL must not point at an internal address.");
                    }
                } catch (UnknownHostException e) {
                    throw notAllowed("The URL is not valid.");
                }
            }
        }
        return uri.toString();
    }

    /**
     * Resolves the host and checks every address it has, just before an attempt.
     *
     * @return why the attempt must not go ahead, or null if it may
     */
    String refusal(URI url) {
        if (settings.allowPrivateNetworks()) {
            return null;
        }
        try {
            for (InetAddress address : InetAddress.getAllByName(stripBrackets(url.getHost()))) {
                if (isInternal(address)) {
                    return "Refused: " + url.getHost() + " resolves to an internal address (" + address.getHostAddress() + ")";
                }
            }
            return null;
        } catch (UnknownHostException e) {
            return "Unknown host " + url.getHost();
        }
    }

    static boolean isInternal(InetAddress a) {
        if (a.isAnyLocalAddress() || a.isLoopbackAddress() || a.isLinkLocalAddress() || a.isSiteLocalAddress()
                || a.isMulticastAddress()) {
            return true;
        }
        byte[] b = a.getAddress();
        if (b.length == 4) {
            int first = b[0] & 0xff;
            int second = b[1] & 0xff;
            return first == 0                                    // "this" network
                    || (first == 100 && second >= 64 && second < 128) // carrier-grade NAT
                    || (first == 192 && second == 0 && (b[2] & 0xff) == 0) // IETF protocol assignments
                    || (first == 198 && (second == 18 || second == 19)) // benchmarking
                    || first >= 240;                                // reserved and broadcast
        }
        int first = b[0] & 0xff;
        if ((first & 0xfe) == 0xfc) {                               // unique local fc00::/7
            return true;
        }
        boolean v4Mapped = true;                                    // ::ffff:a.b.c.d
        for (int i = 0; i < 10; i++) {
            v4Mapped &= b[i] == 0;
        }
        if (v4Mapped && (b[10] & 0xff) == 0xff && (b[11] & 0xff) == 0xff) {
            try {
                return isInternal(InetAddress.getByAddress(new byte[] {b[12], b[13], b[14], b[15]}));
            } catch (UnknownHostException e) {
                return true;
            }
        }
        return false;
    }

    private static boolean isIpLiteral(String host) {
        return host.startsWith("[") || host.matches("[0-9.]+");
    }

    private static String stripBrackets(String host) {
        return host.startsWith("[") && host.endsWith("]") ? host.substring(1, host.length() - 1) : host;
    }

    private static BusinessRuleViolation notAllowed(String message) {
        return new BusinessRuleViolation("webhook-url-not-allowed", message);
    }
}
