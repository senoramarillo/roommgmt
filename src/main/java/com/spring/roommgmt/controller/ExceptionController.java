package com.spring.roommgmt.controller;

import com.spring.roommgmt.controller.dto.ApiErrorResponse;
import com.spring.roommgmt.service.exception.DuplicateKeyException;
import com.spring.roommgmt.service.exception.InvalidRequestException;
import com.spring.roommgmt.service.exception.OperationNotPermittedException;
import com.spring.roommgmt.service.exception.ResourceConflictException;
import com.spring.roommgmt.service.exception.ResourceNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Instant;
import java.util.Map;

import static java.util.stream.Collectors.toMap;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.NOT_FOUND;

/**
 * Global Exception Handler Controller.
 * Handles exceptions thrown across the application and maps them to appropriate HTTP responses.
 * Uses @ControllerAdvice to provide centralized exception handling for all controllers.
 */
@ControllerAdvice
public class ExceptionController {

    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<ApiErrorResponse> throwConflict(DuplicateKeyException exception, HttpServletRequest request) {
        return buildErrorResponse(CONFLICT, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(ResourceConflictException.class)
    public ResponseEntity<ApiErrorResponse> throwResourceConflict(ResourceConflictException exception, HttpServletRequest request) {
        return buildErrorResponse(CONFLICT, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(OperationNotPermittedException.class)
    public ResponseEntity<ApiErrorResponse> throwForbidden(OperationNotPermittedException exception, HttpServletRequest request) {
        return buildErrorResponse(FORBIDDEN, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(InvalidRequestException.class)
    public ResponseEntity<ApiErrorResponse> throwBadRequest(InvalidRequestException exception, HttpServletRequest request) {
        return buildErrorResponse(BAD_REQUEST, exception.getMessage(), request, Map.of());
    }

    /**
     * Handles violated database constraints, e.g. a duplicate that slipped past the service check
     * because two requests arrived at the same time.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiErrorResponse> throwDataConflict(DataIntegrityViolationException exception, HttpServletRequest request) {
        return buildErrorResponse(CONFLICT, "The request conflicts with existing data", request, Map.of());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> throwTypeMismatch(MethodArgumentTypeMismatchException exception, HttpServletRequest request) {
        return buildErrorResponse(BAD_REQUEST, "Invalid value for parameter '" + exception.getName() + "'", request, Map.of());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> throwUnreadableBody(HttpMessageNotReadableException exception, HttpServletRequest request) {
        return buildErrorResponse(BAD_REQUEST, "Request body is missing or not valid JSON", request, Map.of());
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> throwNotFound(ResourceNotFoundException exception, HttpServletRequest request) {
        return buildErrorResponse(NOT_FOUND, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> throwValidationError(MethodArgumentNotValidException exception, HttpServletRequest request) {
        var validationErrors = exception.getBindingResult()
                .getFieldErrors()
                .stream()
                .collect(toMap(
                        FieldError::getField,
                        fieldError -> fieldError.getDefaultMessage() == null ? "Invalid value" : fieldError.getDefaultMessage(),
                        (left, right) -> left
                ));
        return buildErrorResponse(BAD_REQUEST, "Request validation failed", request, validationErrors);
    }

    private ResponseEntity<ApiErrorResponse> buildErrorResponse(
            HttpStatus status,
            String message,
            HttpServletRequest request,
            Map<String, String> validationErrors
    ) {
        return ResponseEntity.status(status).body(new ApiErrorResponse(
                Instant.now(),
                status.value(),
                status.getReasonPhrase(),
                message == null || message.isBlank() ? status.getReasonPhrase() : message,
                request.getRequestURI(),
                validationErrors
        ));
    }
}
