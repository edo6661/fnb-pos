package com.kopinusa.pos.domain.exception;

public class ConflictException extends DomainException {

    private final Object details;

    public ConflictException(String code, String message) {
        this(code, message, null);
    }

    public ConflictException(String code, String message, Object details) {
        super(code, message);
        this.details = details;
    }

    public Object getDetails() {
        return details;
    }
}
