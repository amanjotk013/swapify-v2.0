package com.swapify.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Map;

// Centralized error handler that formats all server and API errors into consistent JSON responses.
// Matches the errorHandler.js middleware in the Node.js backend.
@RestControllerAdvice
public class GlobalExceptionHandler {

    // Handles custom API exceptions (such as 400 Bad Request or 403 Forbidden).
    @ExceptionHandler(CustomApiException.class)
    public ResponseEntity<Map<String, Object>> handleCustomApiException(CustomApiException ex) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", false);
        if (ex.getExtraFields() != null) {
            body.putAll(ex.getExtraFields());
        }
        body.put("message", ex.getMessage());
        return ResponseEntity.status(ex.getStatusCode()).body(body);
    }

    // Handles 404 Not Found errors for undefined API endpoints.
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFoundException(NoResourceFoundException ex, HttpServletRequest request) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", false);
        body.put("message", "Not Found - The requested URL " + request.getRequestURI() + " does not exist.");
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }

    // Handles all other unexpected server errors (500 Internal Server Error).
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGeneralException(Exception ex) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", false);
        body.put("message", ex.getMessage() != null ? ex.getMessage() : "An unexpected server error occurred.");
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(body);
    }
}
