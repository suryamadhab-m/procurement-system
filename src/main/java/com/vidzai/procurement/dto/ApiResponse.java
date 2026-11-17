package com.vidzai.procurement.dto;

import lombok.Getter;

import java.time.LocalDateTime;

/**
 * Standard wrapper for successful responses:
 * { "success": true, "message": "...", "data": {...}, "timestamp": "..." }
 */
@Getter
public class ApiResponse<T> {

    private final boolean success;
    private final String message;
    private final T data;
    private final LocalDateTime timestamp;

    private ApiResponse(boolean success, String message, T data) {
        this.success = success;
        this.message = message;
        this.data = data;
        this.timestamp = LocalDateTime.now();
    }

    public static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(true, message, data);
    }
}
