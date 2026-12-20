package com.flownex.auth.application;

import com.flownex.shared.api.ErrorCoded;

public class InvalidCredentialsException extends RuntimeException implements ErrorCoded {

    public InvalidCredentialsException() {
        super("Invalid username or password");
    }

    @Override
    public String code() {
        return "AUTH_INVALID_CREDENTIALS";
    }
}
