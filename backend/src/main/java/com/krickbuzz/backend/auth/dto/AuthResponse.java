package com.krickbuzz.backend.auth.dto;

/** Issued bearer token and the authenticated user view. */
public record AuthResponse(String token, UserView user) {}
