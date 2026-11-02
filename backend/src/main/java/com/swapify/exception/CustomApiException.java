package com.swapify.exception;

import org.springframework.http.HttpStatus;

import java.util.Map;

// Custom runtime exception to handle expected API error responses with a custom HTTP status code and optional payload fields.
public class CustomApiException extends RuntimeException {

    private final int statusCode;
    private final Map<String, Object> extraFields;

    // Creates an API exception with HTTP status code as integer and error message.
    public CustomApiException(int statusCode, String message) {
        this(statusCode, message, null);
    }

    // Creates an API exception with HttpStatus enum and error message.
    public CustomApiException(HttpStatus status, String message) {
        this(status.value(), message, null);
    }

    // Creates an API exception with status code, message, and additional response fields.
    public CustomApiException(int statusCode, String message, Map<String, Object> extraFields) {
        super(message);
        this.statusCode = statusCode;
        this.extraFields = extraFields;
    }

    // Creates an API exception with HttpStatus enum, message, and additional response fields.
    public CustomApiException(HttpStatus status, String message, Map<String, Object> extraFields) {
        super(message);
        this.statusCode = status.value();
        this.extraFields = extraFields;
    }

    // Returns the HTTP status code for this error.
    public int getStatusCode() {
        return this.statusCode;
    }

    // Returns any extra response fields.
    public Map<String, Object> getExtraFields() {
        return this.extraFields;
    }
}
