package com.krickbuzz.backend.chat.dto;

import java.util.UUID;

/** Public author identity shown beside a message. */
public record ChatUser(UUID id, String name) {}
