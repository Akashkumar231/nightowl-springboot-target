package com.nightowl.devtrack.exception;

import static org.assertj.core.api.Assertions.assertThat;

import com.nightowl.devtrack.dto.ApiErrorResponse;
import com.nightowl.devtrack.dto.TaskRequest;
import com.nightowl.devtrack.entity.TaskStatus;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.context.request.ServletWebRequest;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final ServletWebRequest request =
            new ServletWebRequest(new MockHttpServletRequest("GET", "/api/projects/99"));

    @SuppressWarnings("unused")
    private void sampleEndpoint(String body) {
        // only used to build a MethodParameter for MethodArgumentNotValidException
    }

    private static void assertBody(ResponseEntity<?> response, HttpStatus status, String message) {
        assertThat(response.getStatusCode()).isEqualTo(status);
        assertThat(response.getBody()).isInstanceOf(ApiErrorResponse.class);
        ApiErrorResponse body = (ApiErrorResponse) response.getBody();
        assertThat(body.status()).isEqualTo(status.value());
        assertThat(body.error()).isEqualTo(status.getReasonPhrase());
        assertThat(body.message()).isEqualTo(message);
        assertThat(body.path()).isEqualTo("/api/projects/99");
        assertThat(body.timestamp()).isNotNull();
    }

    @Test
    void handleNotFound_returns404() {
        assertBody(handler.handleNotFound(ResourceNotFoundException.forId("Project", 99L), request),
                HttpStatus.NOT_FOUND, "Project not found with id: 99");
    }

    @Test
    void handleConflict_mapsDuplicateAndInvalidTransitionTo409() {
        assertBody(handler.handleConflict(new DuplicateResourceException("exists"), request),
                HttpStatus.CONFLICT, "exists");

        ResponseEntity<ApiErrorResponse> transition = handler.handleConflict(
                new InvalidTaskStatusTransitionException(TaskStatus.TODO, TaskStatus.COMPLETED), request);
        assertThat(transition.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(transition.getBody().message()).contains("TODO", "COMPLETED");
    }

    @Test
    void handleBusinessRule_returns422() {
        assertBody(handler.handleBusinessRule(new BusinessRuleViolationException("rule broken"), request),
                HttpStatus.UNPROCESSABLE_CONTENT, "rule broken");
    }

    @Test
    void handleDataIntegrity_returns409WithoutLeakingDetails() {
        ResponseEntity<ApiErrorResponse> response = handler.handleDataIntegrity(
                new DataIntegrityViolationException("could not execute statement; SQL [secret]"), request);

        assertBody(response, HttpStatus.CONFLICT, "The request conflicts with existing data");
    }

    @Test
    void handleUnexpected_returns500WithGenericMessage() {
        ResponseEntity<ApiErrorResponse> response = handler.handleUnexpected(
                new IllegalStateException("internal detail that must not be exposed"), request);

        assertBody(response, HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred");
    }

    @Test
    void handleConstraintViolation_returns400WithFieldViolations() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Set<ConstraintViolation<TaskRequest>> found =
                    factory.getValidator().validate(new TaskRequest(" ", null, null, null, null));
            ConstraintViolationException exception = new ConstraintViolationException(new HashSet<>(found));

            ApiErrorResponse body = handler.handleConstraintViolation(exception, request).getBody();

            assertThat(body.status()).isEqualTo(400);
            assertThat(body.violations()).extracting(ApiErrorResponse.FieldViolation::field)
                    .containsExactlyInAnyOrder("title", "projectId");
        }
    }

    @Test
    void handleMethodArgumentNotValid_returns400WithFieldErrors() throws NoSuchMethodException {
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "projectRequest");
        bindingResult.addError(new FieldError("projectRequest", "name", "Project name is required"));
        MethodParameter parameter = new MethodParameter(
                GlobalExceptionHandlerTest.class.getDeclaredMethod("sampleEndpoint", String.class), 0);
        MethodArgumentNotValidException exception = new MethodArgumentNotValidException(parameter, bindingResult);

        ResponseEntity<Object> response =
                handler.handleMethodArgumentNotValid(exception, new HttpHeaders(), HttpStatus.BAD_REQUEST, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        ApiErrorResponse body = (ApiErrorResponse) response.getBody();
        assertThat(body.message()).isEqualTo("Validation failed");
        assertThat(body.violations()).containsExactly(
                new ApiErrorResponse.FieldViolation("name", "Project name is required"));
    }

    @Test
    void handleHttpMessageNotReadable_returns400() {
        HttpMessageNotReadableException exception =
                new HttpMessageNotReadableException("JSON parse error: internals", new MockHttpInputMessage(new byte[0]));

        ResponseEntity<Object> response = handler.handleHttpMessageNotReadable(
                exception, new HttpHeaders(), HttpStatus.BAD_REQUEST, request);

        assertBody(response, HttpStatus.BAD_REQUEST, "Malformed request body or invalid field value");
    }

    @Test
    void handleExceptionInternal_usesProblemDetailTextWhenPresent() {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.METHOD_NOT_ALLOWED,
                "Method 'PATCH' is not supported.");

        ResponseEntity<Object> response = handler.handleExceptionInternal(
                new IllegalArgumentException("x"), problem, new HttpHeaders(), HttpStatus.METHOD_NOT_ALLOWED, request);

        assertBody(response, HttpStatus.METHOD_NOT_ALLOWED, "Method 'PATCH' is not supported.");
    }

    @Test
    void handleExceptionInternal_withoutBody_fallsBackToReasonPhrase() {
        ResponseEntity<Object> response = handler.handleExceptionInternal(
                new IllegalArgumentException("x"), null, new HttpHeaders(), HttpStatus.NOT_FOUND, request);

        assertBody(response, HttpStatus.NOT_FOUND, "Not Found");
    }
}
