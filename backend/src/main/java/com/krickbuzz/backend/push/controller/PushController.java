package com.krickbuzz.backend.push.controller;

import java.util.Map;
import java.util.UUID;
import com.krickbuzz.backend.push.dto.PushSubscriptionRequest;
import com.krickbuzz.backend.push.dto.PushUnsubscribeRequest;
import com.krickbuzz.backend.push.service.PushSender;
import com.krickbuzz.backend.push.service.PushSubscriptionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Exposes the public VAPID key and signed-in browser subscription controls. */
@RestController
@RequestMapping("/api/push")
public class PushController {
    private final PushSender sender;
    private final PushSubscriptionService subscriptions;

    public PushController(PushSender sender, PushSubscriptionService subscriptions) {
        this.sender = sender;
        this.subscriptions = subscriptions;
    }

    /** Lets the frontend discover whether push is configured. */
    @GetMapping("/config")
    public Map<String, Object> config() { return Map.of("enabled", sender.enabled(), "publicKey", sender.publicKey()); }

    /** Registers the current browser for wicket notifications. */
    @PostMapping("/subscriptions")
    public ResponseEntity<Void> subscribe(@AuthenticationPrincipal Jwt jwt,
                                          @Valid @RequestBody PushSubscriptionRequest request) {
        subscriptions.subscribe(UUID.fromString(jwt.getSubject()), request);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    /** Disables wicket push on one browser owned by this account. */
    @PostMapping("/subscriptions/remove")
    public ResponseEntity<Void> unsubscribe(@AuthenticationPrincipal Jwt jwt,
                                            @Valid @RequestBody PushUnsubscribeRequest request) {
        subscriptions.unsubscribe(UUID.fromString(jwt.getSubject()), request.endpoint());
        return ResponseEntity.noContent().build();
    }
}
