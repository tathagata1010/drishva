package com.drishva.engine.ingestion;

/** Raised when a YouTube Data API call fails (network, quota, auth). Triggers job retry/backoff. */
public class YouTubeApiException extends RuntimeException {

    public YouTubeApiException(String message, Throwable cause) {
        super(message, cause);
    }
}
