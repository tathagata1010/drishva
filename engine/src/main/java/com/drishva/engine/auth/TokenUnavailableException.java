package com.drishva.engine.auth;

/**
 * Thrown when a creator has no usable Google credentials (missing/expired/revoked refresh token).
 * Callers should surface this as "please reconnect your channel" rather than retrying forever.
 */
public class TokenUnavailableException extends RuntimeException {

    public TokenUnavailableException(String message) {
        super(message);
    }

    public TokenUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
