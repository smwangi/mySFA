/**
 * Notifications (ADR 0015): email to staff about work assigned to them and, for those who want
 * activity alerts, upcoming and overdue visits. Messages go through an outbox: they are queued
 * in the transaction that causes them, sent afterwards with retries, and every attempt is logged.
 */
@org.springframework.modulith.ApplicationModule(displayName = "Notifications")
package com.samwan.mysfa.notifications;
