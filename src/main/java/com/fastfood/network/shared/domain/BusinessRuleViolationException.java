package com.fastfood.network.shared.domain;

/** Raised when a command violates an invariant of the restaurant domain. */
public class BusinessRuleViolationException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public BusinessRuleViolationException(String message) {
        super(message);
    }
}
