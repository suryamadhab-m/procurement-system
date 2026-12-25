package com.vidzai.procurement.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Converts exceptions into one consistent JSON error format:
 * { "success": false, "status": 404, "error": "Not Found", "message": "...", "details": {...}, "timestamp": "..." }
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** 404 - request ID does not exist. */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<Map<String, Object>> notFound(ResourceNotFoundException ex) {
        return build(HttpStatus.NOT_FOUND, ex.getMessage(), null);
    }

    /** 409 - action not allowed in the current status (e.g. request already APPROVED). */
    @ExceptionHandler(InvalidRequestStateException.class)
    public ResponseEntity<Map<String, Object>> invalidState(InvalidRequestStateException ex) {
        return build(HttpStatus.CONFLICT, ex.getMessage(), null);
    }

    /** 400 - status value is not APPROVED / REJECTED / CANCELLED. */
    @ExceptionHandler(InvalidStatusException.class)
    public ResponseEntity<Map<String, Object>> invalidStatus(InvalidStatusException ex) {
        return build(HttpStatus.BAD_REQUEST, ex.getMessage(), null);
    }

    /** 400 - @Valid failed: returns every field error, e.g. {"quantity": "Quantity must be greater than zero"}. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> validation(MethodArgumentNotValidException ex) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(err -> fieldErrors.putIfAbsent(err.getField(), err.getDefaultMessage()));
        return build(HttpStatus.BAD_REQUEST, "Validation failed", fieldErrors);
    }

    /** 400 - body missing, broken JSON, or wrong type (e.g. "quantity": "five"). */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> unreadable(HttpMessageNotReadableException ex) {
        return build(HttpStatus.BAD_REQUEST,
                "Request body is missing or invalid. Check the JSON format: quantity must be a whole number "
                        + "and estimatedPrice must be a number.", null);
    }

    /** 400 - path variable has the wrong type (e.g. /api/purchase-requests/abc). */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, Object>> typeMismatch(MethodArgumentTypeMismatchException ex) {
        String expectedType = ex.getRequiredType() == LocalDate.class
                ? "a date in yyyy-MM-dd format"
                : "a number";
        return build(HttpStatus.BAD_REQUEST,
                "Invalid value '" + ex.getValue() + "' for '" + ex.getName() + "'. It must be " + expectedType + ".",
                null);
    }

    /** 401 - wrong email or password (Milestone 4). */
    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<Map<String, Object>> unauthorized(UnauthorizedException ex) {
        return build(HttpStatus.UNAUTHORIZED, ex.getMessage(), null);
    }

    /** 403 - signed in, but the role is not allowed (@PreAuthorize, Milestone 4). */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> accessDenied(AccessDeniedException ex) {
        return build(HttpStatus.FORBIDDEN, "You do not have permission for this action", null);
    }

    /** 403 - user lacks the role, is not the owner, or tries to approve their own requisition. */
    @ExceptionHandler(ForbiddenActionException.class)
    public ResponseEntity<Map<String, Object>> forbidden(ForbiddenActionException ex) {
        return build(HttpStatus.FORBIDDEN, ex.getMessage(), null);
    }

    /** 409 - unique value already used (GST number, email, employee code, category code). */
    @ExceptionHandler(DuplicateResourceException.class)
    public ResponseEntity<Map<String, Object>> duplicate(DuplicateResourceException ex) {
        return build(HttpStatus.CONFLICT, ex.getMessage(), null);
    }

    /** 400 - business rule on the input failed (e.g. comments required, no items). */
    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<Map<String, Object>> badRequest(BadRequestException ex) {
        return build(HttpStatus.BAD_REQUEST, ex.getMessage(), null);
    }

    /** 400 - a required header is missing. */
    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<Map<String, Object>> missingHeader(MissingRequestHeaderException ex) {
        return build(HttpStatus.BAD_REQUEST, ex.getHeaderName() + " header is required.", null);
    }

    private ResponseEntity<Map<String, Object>> build(HttpStatus status, String message, Object details) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", false);
        body.put("status", status.value());
        body.put("error", status.getReasonPhrase());
        body.put("message", message);
        if (details != null) {
            body.put("details", details);
        }
        body.put("timestamp", LocalDateTime.now());
        return ResponseEntity.status(status).body(body);
    }
}