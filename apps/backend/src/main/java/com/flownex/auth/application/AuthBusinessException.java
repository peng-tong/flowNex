package com.flownex.auth.application;

import org.springframework.http.HttpStatus;

public final class AuthBusinessException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    private AuthBusinessException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public static AuthBusinessException accountDisabled() {
        return new AuthBusinessException(
                HttpStatus.UNAUTHORIZED,
                "AUTH_ACCOUNT_DISABLED",
                "The account has been disabled"
        );
    }

    public static AuthBusinessException duplicateUsername() {
        return new AuthBusinessException(
                HttpStatus.CONFLICT,
                "USER_USERNAME_EXISTS",
                "The username already exists"
        );
    }

    public static AuthBusinessException invalidRole(String roleCodes) {
        return new AuthBusinessException(
                HttpStatus.BAD_REQUEST,
                "USER_INVALID_ROLE",
                "Unknown or inactive role: " + roleCodes
        );
    }

    public static AuthBusinessException invalidStatus() {
        return new AuthBusinessException(
                HttpStatus.BAD_REQUEST,
                "USER_INVALID_STATUS",
                "Status must be ACTIVE or INACTIVE"
        );
    }

    public static AuthBusinessException adminProtection() {
        return new AuthBusinessException(
                HttpStatus.CONFLICT,
                "USER_ADMIN_PROTECTION",
                "The operation would remove the current or last active administrator"
        );
    }

    public static AuthBusinessException userNotFound() {
        return new AuthBusinessException(
                HttpStatus.NOT_FOUND,
                "USER_NOT_FOUND",
                "The user does not exist"
        );
    }

    public HttpStatus status() {
        return status;
    }

    public String code() {
        return code;
    }
}
