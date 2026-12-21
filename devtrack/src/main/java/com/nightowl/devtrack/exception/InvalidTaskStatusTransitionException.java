package com.nightowl.devtrack.exception;

import com.nightowl.devtrack.entity.TaskStatus;

/**
 * Thrown when a task status change is not permitted by the workflow. Mapped to HTTP 409.
 */
public class InvalidTaskStatusTransitionException extends RuntimeException {

    public InvalidTaskStatusTransitionException(TaskStatus from, TaskStatus to) {
        super("Cannot change task status from " + from + " to " + to
                + ". Allowed targets: " + from.allowedTransitions());
    }
}
