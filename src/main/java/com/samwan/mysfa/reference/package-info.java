/**
 * Reference data: the lists other contexts pick values from (countries, regions, industries,
 * sales stages, ...). A generic supporting subdomain, so it is deliberately plain CRUD with no
 * aggregate behavior beyond simple invariants (ADR 0009).
 */
@org.springframework.modulith.ApplicationModule(displayName = "Reference data")
package com.samwan.mysfa.reference;
