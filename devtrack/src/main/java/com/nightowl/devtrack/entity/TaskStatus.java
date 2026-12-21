package com.nightowl.devtrack.entity;

import java.util.EnumSet;
import java.util.Set;

/**
 * Lifecycle states of a {@link Task}.
 *
 * <p>Allowed transitions:</p>
 * <ul>
 *   <li>TODO to IN_PROGRESS or BLOCKED</li>
 *   <li>IN_PROGRESS to TODO, COMPLETED or BLOCKED</li>
 *   <li>BLOCKED to TODO or IN_PROGRESS</li>
 *   <li>COMPLETED to IN_PROGRESS (re-open)</li>
 * </ul>
 */
public enum TaskStatus {
    TODO,
    IN_PROGRESS,
    COMPLETED,
    BLOCKED;

    /**
     * Returns the set of statuses a task may move to from this status.
     */
    public Set<TaskStatus> allowedTransitions() {
        return switch (this) {
            case TODO -> EnumSet.of(IN_PROGRESS, BLOCKED);
            case IN_PROGRESS -> EnumSet.of(TODO, COMPLETED, BLOCKED);
            case BLOCKED -> EnumSet.of(TODO, IN_PROGRESS);
            case COMPLETED -> EnumSet.of(IN_PROGRESS);
        };
    }

    public boolean canTransitionTo(TaskStatus target) {
        return allowedTransitions().contains(target);
    }
}
