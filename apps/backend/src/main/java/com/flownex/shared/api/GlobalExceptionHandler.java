package com.flownex.shared.api;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import com.flownex.auth.application.AuthBusinessException;
import com.flownex.auth.application.InvalidCredentialsException;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Comparator;
import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(NotLoginException.class)
    public ResponseEntity<ApiError> handleNotLoggedIn() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(new ApiError(
                        "AUTH_NOT_LOGGED_IN",
                        "Authentication required",
                        List.of(),
                        currentTraceId()
                ));
    }

    @ExceptionHandler(NotPermissionException.class)
    public ResponseEntity<ApiError> handlePermissionDenied() {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(new ApiError(
                        "AUTH_PERMISSION_DENIED",
                        "Permission denied",
                        List.of(),
                        currentTraceId()
                ));
    }

    @ExceptionHandler(AuthBusinessException.class)
    public ResponseEntity<ApiError> handleAuthBusiness(AuthBusinessException exception) {
        return ResponseEntity.status(exception.status())
                .body(new ApiError(
                        exception.code(),
                        exception.getMessage(),
                        List.of(),
                        currentTraceId()
                ));
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiError> handleBusiness(BusinessException exception) {
        return ResponseEntity.status(exception.status())
                .body(new ApiError(
                        exception.code(),
                        exception.getMessage(),
                        exception.fieldErrors(),
                        currentTraceId()
                ));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException exception) {
        List<FieldErrorItem> fieldErrors = exception.getBindingResult()
                .getFieldErrors()
                .stream()
                .sorted(Comparator.comparing(error -> error.getField()))
                .map(error -> new FieldErrorItem(error.getField(), error.getDefaultMessage()))
                .toList();

        return ResponseEntity.badRequest()
                .body(new ApiError(
                        "VALIDATION_FAILED",
                        "Request validation failed",
                        fieldErrors,
                        currentTraceId()
                ));
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ApiError> handleInvalidCredentials() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(new ApiError(
                        "AUTH_INVALID_CREDENTIALS",
                        "Invalid username or password",
                        List.of(),
                        currentTraceId()
                ));
    }

    private String currentTraceId() {
        return MDC.get(TraceIdFilter.TRACE_ID_MDC_KEY);
    }
}
