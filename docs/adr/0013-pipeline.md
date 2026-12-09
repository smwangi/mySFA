# 13. Pipeline: opportunities, stage transitions, sales and targets

- Status: Accepted
- Date: 2026-12-08

## Context

The legacy `opportunities`, `sales` and `targets` tables stored amounts and probabilities as
text and references as bare numbers. A deal's stage was just a column that any update could
overwrite, so there was no history and no rules (a "won" deal could quietly go back to
prospecting). Opportunities were the last resource served by the generic CRUD layer.

## Decision

A `pipeline` module with three aggregates. It keeps every legacy field and replaces the generic
CRUD layer, which is deleted.

- **Opportunity.**
  - Fields: name, description (the legacy `o_descriptionxxx` is folded in), next step, the
    account (required, and visible to the caller), a contact (must belong to the account),
    product, lead source, opportunity type, industry (the legacy `sector_id`) and country.
    Industry and country default to the account's.
  - Money: amount as `Money`, probability 0–100, expected close date.
  - Ownership: an owner, scoped like accounts.
  - Legacy `visit_id` returned with the fieldwork module (ADR 0014).
  - The **stage changes only through** `POST /opportunities/{id}/stage-transitions`, which
    writes an append-only history row (from, to, probability, note, when, who). The rules:
    - Status follows the stage's outcome (OPEN, WON, LOST from reference data); new
      opportunities start in an open stage.
    - An open stage takes its default probability or a requested one; WON is 100, LOST is 0.
    - Winning needs an amount. **WON is final**: no further stage changes, no amount
      changes, no delete. LOST can be reopened.
    - Reaching WON **records the sale in the same transaction** (credited to the owner,
      dated today in UTC) and publishes `OpportunityWon`. Reaching LOST publishes
      `OpportunityLost`.
- **Sale.** Fields: account, product, seller (legacy `saleby`), date, amount as `Money`,
  country, details and active. A sale is either produced by a won opportunity (one sale per
  opportunity) or entered directly. Sales from won deals can be deactivated but not deleted.
- **Target.** A yearly quota with an amount in `Money`, for the whole company, one country
  (the legacy model), one person, or one person in one country. There is one per combination.
  `GET /targets/{id}/attainment` adds up the active sales of that year matching the country
  and person in the target's currency. It reports the percentage reached and how many matching
  sales were in other currencies and so not counted, because mySFA does not convert currencies.
- **Access.**
  - Opportunities and sales use the ownership scope of ADR 0011, now published by the identity
    module as `OwnershipScopes` so that customers and pipeline share it. Sales are scoped by
    seller. The new `PIPELINE_ACCESS_ALL` permission opens everything.
  - Deleting needs ADMIN, SALES_MANAGER, INTEGRATION or that permission.
  - Targets: company and country targets are visible to everyone, a person's target to those
    whose scope includes them. Setting targets needs ADMIN or `TARGETS_MANAGE`.
  - Both new permissions are granted to Administrators.
- The pipeline reads other modules only through their published APIs: `CustomerLookup` (new),
  `ProductCatalog`, `StaffDirectory` and `ReferenceLookup.salesStage` (new).

## Consequences

The generic CRUD layer (`CrudController`, `AbstractBaseService`, `EntityIds`, the `model`
classes it served) is gone. Only three legacy tables remain: `account_visits` (fieldwork,
Phase 9) and `audit_trail` and `email_logs` (Phase 10).
