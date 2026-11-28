package com.studyhub.service;

/** Thrown when user input violates a business rule. The message is shown to the user verbatim. */
public class ValidationException extends RuntimeException {
    public ValidationException(String message) { super(message); }
}
