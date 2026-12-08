package com.samwan.mysfa.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import com.samwan.mysfa.shared.domain.UuidV7;
import com.samwan.mysfa.shared.security.Permission;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class IdentityDomainTest {

    @Test
    void emailsAreNormalized() {
        User user = new User(UuidV7.next(), "  Jane.Doe@Example.COM ", "Jane", null, "Doe");
        assertThat(user.email()).isEqualTo("jane.doe@example.com");
        assertThat(user.displayName()).isEqualTo("Jane Doe");
        assertThat(user.isActive()).isTrue();
        assertThatIllegalArgumentException().isThrownBy(() -> new User(UuidV7.next(), "not-an-email", "X", null, null));
    }

    @Test
    void emailBelongsToTheIdentityProviderOnceLinked() {
        User user = new User(UuidV7.next(), "jane@example.com", "Jane", null, null);
        user.changeEmail("jane.doe@example.com");
        user.linkTo("sub-1");

        assertThatThrownBy(() -> user.changeEmail("other@example.com"))
                .isInstanceOfSatisfying(BusinessRuleViolation.class,
                        e -> assertThat(e.code()).isEqualTo("email-managed-by-identity-provider"));
        user.changeEmail("JANE.DOE@example.com"); // same address: no change
        assertThatThrownBy(() -> user.linkTo("sub-2")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void usersCannotManageThemselves() {
        User user = new User(UuidV7.next(), "jane@example.com", "Jane", null, null);
        assertThatThrownBy(() -> user.reportTo(user.getId())).isInstanceOf(BusinessRuleViolation.class);
    }

    @Test
    void aRegionNeedsACountry() {
        User user = new User(UuidV7.next(), "jane@example.com", "Jane", null, null);
        assertThatThrownBy(() -> user.assignTerritory(null, UUID.randomUUID()))
                .isInstanceOfSatisfying(BusinessRuleViolation.class, e -> assertThat(e.code()).isEqualTo("region-without-country"));
    }

    @Test
    void inactiveGroupsGrantNothing() {
        UserGroup group = new UserGroup(UuidV7.next(), "EDITORS", "Editors", null, null, EnumSet.of(Permission.REFERENCE_DATA_MANAGE));
        assertThat(group.effectivePermissions()).containsExactly(Permission.REFERENCE_DATA_MANAGE);
        group.setActive(false);
        assertThat(group.effectivePermissions()).isEmpty();
    }

    @Test
    void countryGroupsAdmitOnlyThatCountry() {
        UUID kenya = UUID.randomUUID();
        UserGroup group = new UserGroup(UuidV7.next(), "KE_REPS", "Kenya reps", null, kenya, Set.of());
        assertThat(group.admits(kenya)).isTrue();
        assertThat(group.admits(UUID.randomUUID())).isFalse();
        assertThat(group.admits(null)).isFalse();
    }

    @Test
    void navigationVisibility() {
        UUID admins = UUID.randomUUID();
        UUID kenya = UUID.randomUUID();
        NavigationModule open = new NavigationModule(UuidV7.next(), "CUSTOMERS", "Customers", "building", "/customers", 1);
        NavigationModule adminOnly = new NavigationModule(UuidV7.next(), "ADMIN", "Admin", null, "/admin", 2);
        adminOnly.showTo(Set.of(admins));
        NavigationModule kenyaOnly = new NavigationModule(UuidV7.next(), "MPESA", "M-Pesa", null, "/mpesa", 3);
        kenyaOnly.limitToCountry(kenya);

        assertThat(open.isVisibleTo(Set.of(), null)).isTrue();
        assertThat(adminOnly.isVisibleTo(Set.of(), null)).isFalse();
        assertThat(adminOnly.isVisibleTo(Set.of(admins), null)).isTrue();
        assertThat(kenyaOnly.isVisibleTo(Set.of(), kenya)).isTrue();
        assertThat(kenyaOnly.isVisibleTo(Set.of(), UUID.randomUUID())).isFalse();
        open.setActive(false);
        assertThat(open.isVisibleTo(Set.of(), null)).isFalse();
    }

    @Test
    void pathsAndIconsAreChecked() {
        assertThatIllegalArgumentException().isThrownBy(() -> new NavigationModule(UuidV7.next(), "X", "X", null, "no-slash", 1));
        assertThatIllegalArgumentException().isThrownBy(() -> new NavigationModule(UuidV7.next(), "X", "X", "Bad Icon", "/x", 1));
        assertThatIllegalArgumentException().isThrownBy(() -> new NavigationMenu(UuidV7.next(), UUID.randomUUID(), "X", "X", "/x", 0));
    }
}
