package com.krickbuzz.backend.push.entity;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Browser subscription owned by one signed-in account. */
@Entity
@Table(name = "push_subscriptions")
public class PushSubscription {
    @Id
    @Column(name = "endpoint_hash", length = 64)
    private String endpointHash;
    @Column(name = "user_id", nullable = false)
    private UUID userId;
    @Column(nullable = false, length = 2048)
    private String endpoint;
    @Column(nullable = false, length = 256)
    private String p256dh;
    @Column(name = "auth_secret", nullable = false, length = 128)
    private String authSecret;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected PushSubscription() {}

    public PushSubscription(String endpointHash, UUID userId, String endpoint, String p256dh, String authSecret) {
        this.endpointHash = endpointHash;
        this.userId = userId;
        this.endpoint = endpoint;
        this.p256dh = p256dh;
        this.authSecret = authSecret;
        this.createdAt = Instant.now();
    }

    public String getEndpointHash() { return endpointHash; }
    public UUID getUserId() { return userId; }
    public String getEndpoint() { return endpoint; }
    public String getP256dh() { return p256dh; }
    public String getAuthSecret() { return authSecret; }
}
