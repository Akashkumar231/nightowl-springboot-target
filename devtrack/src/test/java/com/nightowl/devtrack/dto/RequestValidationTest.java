package com.nightowl.devtrack.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.nightowl.devtrack.entity.TaskPriority;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.time.LocalDate;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Bean Validation rules of the request DTOs (project and task).
 */
class RequestValidationTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeFactory() {
        factory.close();
    }

    private static <T> Set<String> invalidFields(T target) {
        return validator.validate(target).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .collect(Collectors.toSet());
    }

    // ---- ProjectRequest ------------------------------------------------------------------------

    @Test
    void projectRequest_valid_hasNoViolations() {
        ProjectRequest request = new ProjectRequest("Alpha", "desc", LocalDate.of(2026, 1, 1), null);

        assertThat(validator.validate(request)).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    void projectRequest_blankName_isRejected(String name) {
        assertThat(invalidFields(new ProjectRequest(name, null, null, null))).containsExactly("name");
    }

    @Test
    void projectRequest_nameLongerThan100_isRejected() {
        assertThat(invalidFields(new ProjectRequest("x".repeat(101), null, null, null))).containsExactly("name");
        assertThat(validator.validate(new ProjectRequest("x".repeat(100), null, null, null))).isEmpty();
    }

    @Test
    void projectRequest_descriptionLongerThan1000_isRejected() {
        assertThat(invalidFields(new ProjectRequest("A", "d".repeat(1001), null, null)))
                .containsExactly("description");
    }

    // ---- TaskRequest ---------------------------------------------------------------------------

    @Test
    void taskRequest_valid_hasNoViolations() {
        TaskRequest request = new TaskRequest("Write tests", "desc", TaskPriority.HIGH, LocalDate.of(2030, 1, 1), 1L);

        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    void taskRequest_missingTitleAndProject_reportsBothFields() {
        assertThat(invalidFields(new TaskRequest(" ", null, null, null, null)))
                .containsExactlyInAnyOrder("title", "projectId");
    }

    @Test
    void taskRequest_titleAndDescriptionTooLong_areRejected() {
        TaskRequest request = new TaskRequest("t".repeat(151), "d".repeat(2001), null, null, 1L);

        assertThat(invalidFields(request)).containsExactlyInAnyOrder("title", "description");
    }

    // ---- TaskStatusUpdateRequest ---------------------------------------------------------------

    @Test
    void statusUpdateRequest_nullStatus_isRejected() {
        assertThat(invalidFields(new TaskStatusUpdateRequest(null))).containsExactly("status");
    }
}
