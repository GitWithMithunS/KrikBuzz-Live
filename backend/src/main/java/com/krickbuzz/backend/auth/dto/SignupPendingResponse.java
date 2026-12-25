package com.krickbuzz.backend.auth.dto;

/** Confirms that a verification email was queued for the submitted address. */
public record SignupPendingResponse(String message) {}
