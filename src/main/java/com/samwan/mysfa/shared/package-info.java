/**
 * Shared kernel: cross-cutting building blocks used by every bounded context: domain primitives
 * ({@code AggregateRoot}, {@code Money}, {@code UuidV7}), API conventions (problem types, ETags,
 * pagination, idempotency), security and persistence configuration.
 *
 * <p>An <em>open</em> module: all its types are available to every other module, as befits a
 * shared kernel. Keep it small and stable; anything specific to one context belongs in that
 * context. See docs/adr/0002-modular-monolith-with-ddd.md.
 */
@ApplicationModule(displayName = "Shared kernel", type = ApplicationModule.Type.OPEN)
package com.samwan.mysfa.shared;

import org.springframework.modulith.ApplicationModule;
