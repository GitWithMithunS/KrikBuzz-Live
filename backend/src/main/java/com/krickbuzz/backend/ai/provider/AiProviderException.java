package com.krickbuzz.backend.ai.provider;

public class AiProviderException extends RuntimeException {
    private final boolean transientFailure;

    public AiProviderException(boolean transientFailure, Throwable cause) {
        super(cause);
        this.transientFailure = transientFailure;
    }

    public boolean isTransientFailure() { return transientFailure; }
}
