package com.samwan.mysfa.customers;

import java.util.UUID;

/** Published when an account gets a new owner. Part of the customers module's API. */
public record AccountReassigned(UUID accountId, UUID previousOwnerId, UUID newOwnerId) {}
