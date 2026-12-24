package com.nisakhantalib.tooltrack.service;

/**
 * The request is valid but the business rules don't allow it right now, for example
 * sending a tool with an expired certificate to a rig. HTTP 409 Conflict.
 */
public class RuleException extends RuntimeException {
    public RuleException(String message) { super(message); }
}
