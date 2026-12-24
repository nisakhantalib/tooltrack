package com.nisakhantalib.tooltrack.service;

import java.util.Map;

/** Input broke a rule. One message per field, for example eta -> "ETA can't be in the past". HTTP 400. */
public class ValidationException extends RuntimeException {
    private final Map<String, String> fieldErrors;

    public ValidationException(Map<String, String> fieldErrors) {
        super("Invalid input: " + fieldErrors);
        this.fieldErrors = Map.copyOf(fieldErrors);
    }

    public Map<String, String> getFieldErrors() { return fieldErrors; }
}
