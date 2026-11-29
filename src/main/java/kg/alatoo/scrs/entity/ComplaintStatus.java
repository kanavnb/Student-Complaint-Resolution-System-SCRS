package kg.alatoo.scrs.entity;

import java.util.Map;
import java.util.Set;

/**
 * Complaint lifecycle. Every status lists the statuses it may move to next, so the
 * workflow rules live in one place instead of being scattered across services.
 */
public enum ComplaintStatus {
    NEW,
    ASSIGNED,
    IN_PROGRESS,
    RESOLUTION_ANNOUNCED,
    CONFIRMED_BY_STUDENT,
    CLOSED;

    private static final Map<ComplaintStatus, Set<ComplaintStatus>> TRANSITIONS = Map.of(
            NEW, Set.of(ASSIGNED, CLOSED),
            ASSIGNED, Set.of(IN_PROGRESS, CLOSED),
            IN_PROGRESS, Set.of(RESOLUTION_ANNOUNCED, CLOSED),
            // the student either accepts the resolution or sends it back to work
            RESOLUTION_ANNOUNCED, Set.of(CONFIRMED_BY_STUDENT, IN_PROGRESS, CLOSED),
            CONFIRMED_BY_STUDENT, Set.of(CLOSED),
            CLOSED, Set.of()
    );

    public boolean canTransitionTo(ComplaintStatus next) {
        return TRANSITIONS.get(this).contains(next);
    }

    /** A resolution exists and can be rated. */
    public boolean isResolved() {
        return this == RESOLUTION_ANNOUNCED || this == CONFIRMED_BY_STUDENT || this == CLOSED;
    }
}
