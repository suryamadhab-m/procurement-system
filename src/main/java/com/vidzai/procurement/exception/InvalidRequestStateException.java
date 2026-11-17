package com.vidzai.procurement.exception;

/** Thrown when an action is not allowed in the request's current status (e.g. editing an APPROVED request). */
public class InvalidRequestStateException extends RuntimeException {
    public InvalidRequestStateException(String message) {
        super(message);
    }
}
