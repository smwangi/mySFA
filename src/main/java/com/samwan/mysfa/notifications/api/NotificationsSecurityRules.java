package com.samwan.mysfa.notifications.api;

import com.samwan.mysfa.shared.security.Permission;
import com.samwan.mysfa.shared.security.RequestAuthorizationRules;
import com.samwan.mysfa.shared.security.Roles;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.stereotype.Component;

/** Outgoing email is for admins and {@link Permission#NOTIFICATIONS_MANAGE} holders: it holds other people's mail. */
@Component
public class NotificationsSecurityRules implements RequestAuthorizationRules {

    @Override
    public void apply(AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry requests) {
        requests.requestMatchers("/api/v1/notifications/**")
                .hasAnyAuthority("ROLE_" + Roles.ADMIN, Permission.NOTIFICATIONS_MANAGE.authority());
    }
}
