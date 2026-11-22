package com.vidzai.procurement.exception;

/** 400 - a business rule about the input failed (e.g. comments required to reject, no items to submit). */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}