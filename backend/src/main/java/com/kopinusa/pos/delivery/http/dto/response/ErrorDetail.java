package com.kopinusa.pos.delivery.http.dto.response;

public record ErrorDetail(
        String code,
        String message,
        Object details
) {
    public static ErrorDetail of(String code, String message) {
        return new ErrorDetail(code, message, null);
    }

    public static ErrorDetail of(String code, String message, Object details) {
        return new ErrorDetail(code, message, details);
    }
}
