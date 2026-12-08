# 11. Customers: accounts, contacts and data scoping

- Status: Accepted
- Date: 2026-12-08

## Context

The legacy `accounts` and `contacts` tables held customer organisations and the people at them.
They referenced everything by bare numbers, packed several emails and phone numbers into
comma-separated strings, stored addresses as free text, and had a `county_id_fk` with no table
behind it. Every user could see every account.

A sales force automation system must show reps their own customers and managers their team's,
while back-office staff and integrations see everything.

## Decision

- **Two aggregates in a `customers` module.** `Account` and `Contact` are separate aggregates;
  a contact refers to its account by id. They are edited independently, so they have separate
  versions (ETags).
  - An **account** has a name, a classification (account type, industry and rating, from
    reference data), website, email and phone, a description, structured **physical and
    postal addresses** (line 1, line 2, city, county, postal code), a country and region, an
    **owner**, and an active flag.
  - A **contact** has a name, a job title, a contact type, and any number of **email
    addresses and phone numbers as rows of their own**. Each row has a label (work, mobile,
    home, other), at most one is primary per kind, and the first is primary by default.
    Updates keep the rows that stay, so their ids are stable. Changing only these rows still
    increments the contact's version.
  - The legacy `county_id_fk` becomes the address's county.
- **Ownership decides visibility.** A caller's scope is:
  - every account for `ADMIN`, `INTEGRATION` clients and holders of the new
    `CUSTOMERS_ACCESS_ALL` permission (granted to the seeded Administrators group);
  - for a `SALES_MANAGER`, their own accounts plus those of everyone who reports to them,
    directly or indirectly (via the identity module's published `StaffDirectory`);
  - otherwise, their own accounts.

  Anything outside the scope is **404**, so its existence does not leak. A contact is visible
  exactly when its account is.
- **Ownership stays inside the scope.** A new account belongs to its creator unless an owner
  is given. Reps cannot hand accounts to others, and managers can only reassign within their
  team. Only unrestricted callers can leave an account unassigned. Integrations without a
  profile create unassigned accounts. Owners must be active users.
- **Deleting** an account soft-deletes its contacts. Only admins, managers, integrations and
  `CUSTOMERS_ACCESS_ALL` holders may delete; reps deactivate (`active: false`) instead.
- **Events**: `AccountCreated` and `AccountReassigned` are published (module API) for the
  audit log and notifications that come later.
- References to other modules go through their published APIs (`ReferenceLookup`,
  `StaffDirectory`) and are enforced by foreign keys. Removing a user's registration leaves
  their accounts unassigned.

## Consequences

The scope is computed per request: one indexed query for the caller's profile, plus one
recursive query for a manager's team. Later modules (pipeline, fieldwork) reuse the same
ownership and scope model.
