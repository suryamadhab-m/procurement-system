package com.vidzai.procurement.exception;

/** 401 - wrong email or password, or the sign-in is no longer valid. */
public class UnauthorizedException extends RuntimeException {
    public UnauthorizedException(String message) {
        super(message);
    }
}