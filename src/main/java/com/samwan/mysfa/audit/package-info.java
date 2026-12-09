/**
 * Audit (ADR 0015): an append-only log of who changed what, when and from where. Every change to
 * an aggregate is recorded in the same database transaction as the change, along with the
 * business events other modules publish.
 */
@org.springframework.modulith.ApplicationModule(displayName = "Audit")
package com.samwan.mysfa.audit;
