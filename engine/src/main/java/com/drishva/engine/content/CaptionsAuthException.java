package com.drishva.engine.content;

/** Thrown when caption access is denied — typically a missing youtube.force-ssl scope (re-login). */
public class CaptionsAuthException extends RuntimeException {

    public CaptionsAuthException(String message, Throwable cause) {
        super(message, cause);
    }
}
