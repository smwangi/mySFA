# 10. Identity and access: staff directory, groups and navigation in mySFA

- Status: Accepted (amends [ADR 0003](0003-authentication-external-identity-provider.md))
- Date: 2026-12-08

## Context

The legacy app had four related tables: `users` (staff directory with logins and passwords),
`usergroups` (per-country groups), and `system_modules` / `system_menus` (navigation, with the
groups allowed to see each entry). Together they decided what each person could see and do.

ADR 0003 moved authentication to an external identity provider (Keycloak locally), whose tokens
carry coarse roles: `ADMIN`, `SALES_MANAGER`, `SALES_REP`, `INTEGRATION`. That leaves open
where finer access and navigation live. The app was never finished, so these capabilities are
kept and modernised rather than dropped.

## Decision

**The identity provider authenticates; mySFA decides access within the app.** A new `identity`
module owns:

- **Users (staff directory).** Admins pre-register people by email with their employment
  details (department, country, region, manager, job title, employee number, ...). On first
  sign-in the profile is linked to the token's subject, but only through a *verified* email.
  A verified email with no registration gets a minimal profile with no groups. mySFA stores no
  passwords. Signed-in users are deactivated, never deleted. A deactivated user is refused
  (401) even while the identity provider still accepts them.
- **User groups**, optionally limited to one country. Groups grant **permissions** from a
  catalog in the shared kernel (`REFERENCE_DATA_MANAGE`, `USERS_MANAGE`,
  `NAVIGATION_MANAGE`; later modules add theirs). Permissions extend roles: the `ADMIN` role
  still allows everything, and module URL rules accept "ADMIN or the permission".
- **Server-driven navigation.** Admins manage modules and menus: name, icon, client path,
  order, country, and the groups that see them (no groups listed means everyone sees it).
  `GET /api/v1/me/navigation` returns the caller's tree. Navigation controls what is shown,
  never what is allowed: every endpoint still checks access itself.
- **`/api/v1/me`**: the caller's profile, roles, permissions and groups, plus self-service
  edits (phone, photo, alerts).

How it works:

- A shared-kernel SPI, `AuthorityContributor`, lets the identity module add `PERM_*`
  authorities to every authenticated request. It also rejects deactivated users. Results are
  cached per subject for 60 seconds (Caffeine). Changes to users or groups clear the cache when
  they commit.
- **No privilege escalation:** a caller without `ADMIN` may grant or revoke a permission (on a
  group, or by changing someone's groups) only if they hold it themselves.
- Departments, countries and regions are checked through the reference module's published
  `ReferenceLookup` API, never its internals. A newly set reference must be active, and a
  region must be in the user's country.
- Groups, navigation and unused registrations are **hard-deleted**, with database cascades for
  memberships and visibility. Retiring is `active = false`. (Hibernate's soft delete would also
  soft-delete element-collection rows, which breaks re-adding a membership.)
- Seeds: groups `ADMINISTRATORS` (all permissions), `SALES_MANAGERS` and `SALES_REPS`, plus a
  default navigation tree for the app's planned areas. No users are seeded.

## Consequences

- Admins manage access in mySFA, not in the identity provider, except for the coarse roles.
- Each request costs at most one cached lookup. A permission change takes effect on commit, or
  within 60 seconds if made some other way.
- Later modules protect their endpoints with roles plus their own permissions, and scope data
  using the directory (managers, regions).
