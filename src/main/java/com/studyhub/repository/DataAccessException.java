package com.studyhub.repository;

/** Unchecked wrapper for database failures, surfaced to the UI as user-friendly errors. */
public class DataAccessException extends RuntimeException {
    public DataAccessException(String message, Throwable cause) { super(message, cause); }
    public DataAccessException(String message) { super(message); }
}
