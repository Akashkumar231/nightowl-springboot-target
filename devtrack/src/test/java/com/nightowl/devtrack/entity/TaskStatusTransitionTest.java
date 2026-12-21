package com.nightowl.devtrack.entity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class TaskStatusTransitionTest {

    @ParameterizedTest
    @CsvSource({
            "TODO, IN_PROGRESS",
            "TODO, BLOCKED",
            "IN_PROGRESS, TODO",
            "IN_PROGRESS, COMPLETED",
            "IN_PROGRESS, BLOCKED",
            "BLOCKED, TODO",
            "BLOCKED, IN_PROGRESS",
            "COMPLETED, IN_PROGRESS"
    })
    void canTransitionTo_allowedTransitions(TaskStatus from, TaskStatus to) {
        assertThat(from.canTransitionTo(to)).isTrue();
    }

    @ParameterizedTest
    @CsvSource({
            "TODO, COMPLETED",
            "TODO, TODO",
            "BLOCKED, COMPLETED",
            "BLOCKED, BLOCKED",
            "COMPLETED, TODO",
            "COMPLETED, BLOCKED",
            "COMPLETED, COMPLETED",
            "IN_PROGRESS, IN_PROGRESS"
    })
    void canTransitionTo_rejectedTransitions(TaskStatus from, TaskStatus to) {
        assertThat(from.canTransitionTo(to)).isFalse();
    }

    @ParameterizedTest
    @EnumSource(TaskStatus.class)
    void allowedTransitions_neverContainsTheStatusItself(TaskStatus status) {
        assertThat(status.allowedTransitions()).doesNotContain(status).isNotEmpty();
    }

    @Test
    void applyStatus_tracksCompletionTimestamp() {
        Task task = new Task("A", null, TaskPriority.LOW, null, new Project("P", null, null, null));
        assertThat(task.getStatus()).isEqualTo(TaskStatus.TODO);

        task.applyStatus(TaskStatus.COMPLETED);
        assertThat(task.getCompletedAt()).isNotNull();

        task.applyStatus(TaskStatus.IN_PROGRESS);
        assertThat(task.getCompletedAt()).isNull();
    }
}
