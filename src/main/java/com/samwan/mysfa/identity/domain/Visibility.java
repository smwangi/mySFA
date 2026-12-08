package com.samwan.mysfa.identity.domain;

import java.util.Collections;
import java.util.Set;
import java.util.UUID;

/** Who sees a navigation entry: everyone when no groups are listed, otherwise members of any listed group. */
final class Visibility {

    private Visibility() {
    }

    static boolean visibleTo(Set<UUID> visibleToGroupIds, Set<UUID> memberOf) {
        return visibleToGroupIds.isEmpty() || !Collections.disjoint(visibleToGroupIds, memberOf);
    }
}
