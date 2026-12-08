package com.amtvm.auth;

import org.springframework.http.HttpStatus;

/**
 * An authentication/account error with an explicit HTTP status.
 *
 * <p>Keeping the status on the exception lets the controller and the global
 * handler return a clear message without leaking details.</p>
 */
public class AuthException extends RuntimeException {

    private final HttpStatus status;

    public AuthException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
