package com.krickbuzz.backend.ai;

public interface AiProvider {
    String name();
    String complete(String prompt);
}
