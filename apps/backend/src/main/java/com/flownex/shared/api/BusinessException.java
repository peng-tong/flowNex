package com.flownex.shared.api;

import org.springframework.http.HttpStatus;

import java.util.List;

public final class BusinessException extends RuntimeException implements ErrorCoded {

    private final HttpStatus status;
    private final String code;
    private final List<FieldErrorItem> fieldErrors;

    private BusinessException(
            HttpStatus status,
            String code,
            String message,
            List<FieldErrorItem> fieldErrors
    ) {
        super(message);
        this.status = status;
        this.code = code;
        this.fieldErrors = List.copyOf(fieldErrors);
    }

    public static BusinessException badRequest(String code, String message) {
        return new BusinessException(HttpStatus.BAD_REQUEST, code, message, List.of());
    }

    public static BusinessException notFound(String code, String message) {
        return new BusinessException(HttpStatus.NOT_FOUND, code, message, List.of());
    }

    public static BusinessException conflict(String code, String message) {
        return new BusinessException(HttpStatus.CONFLICT, code, message, List.of());
    }

    public static BusinessException forbidden(String code, String message) {
        return new BusinessException(HttpStatus.FORBIDDEN, code, message, List.of());
    }

    public HttpStatus status() {
        return status;
    }

    public String code() {
        return code;
    }

    public List<FieldErrorItem> fieldErrors() {
        return fieldErrors;
    }
}
