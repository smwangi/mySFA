package com.samwan.mysfa.fieldwork.domain;

/** Where a visit is in its life: SCHEDULED, then IN_PROGRESS once checked in, then COMPLETED; or CANCELLED. */
public enum VisitStatus {
    SCHEDULED, IN_PROGRESS, COMPLETED, CANCELLED;

    /** COMPLETED and CANCELLED are final. */
    public boolean isFinal() {
        return this == COMPLETED || this == CANCELLED;
    }
}
