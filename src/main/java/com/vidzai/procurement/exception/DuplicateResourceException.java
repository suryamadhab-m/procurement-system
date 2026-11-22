package com.vidzai.procurement.exception;

/** 409 - a unique value already exists (GST number, email, employee code, category code). */
public class DuplicateResourceException extends RuntimeException {
    public DuplicateResourceException(String message) {
        super(message);
    }
}