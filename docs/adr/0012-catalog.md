# 12. Catalog: products, prices and money in the API

- Status: Accepted
- Date: 2026-12-08

## Context

The legacy `products` table held a name, details, a launch date, and a category, product manager
and product owner as bare numbers. It had no price and no external code, both of which the
pipeline (opportunities, sales) needs.

## Decision

- **A `catalog` module with one aggregate, `Product`.** It keeps every legacy field: name,
  description (legacy details), launch date (`LocalDate`), the category (a foreign key to
  reference data), and the **product manager** and **product owner** (foreign keys to users,
  who must be active when assigned). It adds two fields:
  - an optional **SKU**, unique among products that are not deleted, so other systems can
    match products;
  - an optional **list price** using the shared `Money` value object (`numeric(19,4)` plus an
    ISO 4217 currency).
- **Everyone reads the catalog**, including integrations; there is no ownership scoping.
  Changes need `ADMIN` or the new `CATALOG_MANAGE` permission, which is granted to the seeded
  Administrators group.
- **Retire, don't delete.** `active = false` keeps a product on existing deals but stops
  offering it for new ones. `DELETE` is a soft delete for mistakes, and frees the SKU.
- **Money in the API** is `{"amount": "1500.00", "currency": "KES"}` everywhere:
  - The amount is a decimal string, so JavaScript clients never parse it into a float and lose
    cents.
  - Input is non-negative with at most four decimal places, and unknown currencies are
    rejected.
  - Output shows at least the currency's usual number of decimals (`KES` 2, `JPY` 0).
- **Published API:** `ProductCatalog.find(id)` returns a product's name, status and list price,
  for the pipeline.

## Consequences

Opportunities and sales (Phase 8) reference products by id, through `ProductCatalog`. Prices
are per product with a single currency; price lists per country or currency can be added later
without changing the product contract.
