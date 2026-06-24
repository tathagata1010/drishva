package com.drishva.engine.llm;

/** Raised when an LLM provider call fails. */
public class LlmException extends RuntimeException {

    public LlmException(String message, Throwable cause) {
        super(message, cause);
    }
}
