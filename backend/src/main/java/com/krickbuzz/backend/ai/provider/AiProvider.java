package com.krickbuzz.backend.ai.provider;

public interface AiProvider {
    /** Identifies this provider in metrics and circuit state. */
    String name();
    /** Completes one prompt or throws a classified provider failure. */
    String complete(AiRequest request);
}
