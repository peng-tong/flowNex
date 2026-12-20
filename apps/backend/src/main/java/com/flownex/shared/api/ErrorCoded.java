package com.flownex.shared.api;

/**
 * Exposes a stable error code so cross-cutting concerns such as audit logging
 * can persist the same code returned to API clients.
 */
public interface ErrorCoded {

    String code();
}
