package com.samwan.mysfa.customers;

import java.util.UUID;

/** Published when an account is created. Part of the customers module's API. */
public record AccountCreated(UUID accountId, String name, UUID ownerId) {}
