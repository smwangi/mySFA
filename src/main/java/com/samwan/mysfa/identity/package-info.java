/**
 * Identity and access (ADR 0010): the staff directory, user groups and the permissions they
 * grant, and the navigation each user sees. The identity provider authenticates; this module
 * decides what an authenticated person may see and do beyond the token's coarse roles.
 */
@org.springframework.modulith.ApplicationModule(displayName = "Identity and access")
package com.samwan.mysfa.identity;
