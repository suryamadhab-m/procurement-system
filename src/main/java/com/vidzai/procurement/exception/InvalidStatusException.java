package com.vidzai.procurement.exception;

/** Thrown when the requested status value is not one of the allowed values. */
public class InvalidStatusException extends RuntimeException {
    public InvalidStatusException(String message) {
        super(message);
    }
}
