package com.vidzai.procurement.exception;

/** 403 - the user is not allowed to do this (wrong role, not the owner, or approving their own request). */
public class ForbiddenActionException extends RuntimeException {
    public ForbiddenActionException(String message) {
        super(message);
    }
}