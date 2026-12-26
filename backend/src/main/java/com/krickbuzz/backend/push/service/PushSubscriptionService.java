package com.krickbuzz.backend.push.service;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import com.krickbuzz.backend.match.service.MatchService;
import com.krickbuzz.backend.push.dto.PushSubscriptionRequest;
import com.krickbuzz.backend.push.entity.PushDeliveryCursor;
import com.krickbuzz.backend.push.entity.PushSubscription;
import com.krickbuzz.backend.push.repository.PushDeliveryCursorRepository;
import com.krickbuzz.backend.push.repository.PushSubscriptionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Owns each browser subscription and validates its push endpoint and keys. */
@Service
public class PushSubscriptionService {
    private final PushSubscriptionRepository subscriptions;
    private final PushDeliveryCursorRepository cursors;
    private final MatchService matches;
    private final PushSender sender;

    public PushSubscriptionService(PushSubscriptionRepository subscriptions, PushDeliveryCursorRepository cursors,
                                   MatchService matches, PushSender sender) {
        this.subscriptions = subscriptions;
        this.cursors = cursors;
        this.matches = matches;
        this.sender = sender;
    }

    /** Binds the current browser's push subscription to the signed-in user. */
    @Transactional
    public void subscribe(UUID userId, PushSubscriptionRequest request) {
        if (!sender.enabled()) throw new PushUnavailable();
        validateEndpoint(request.endpoint());
        validateKey(request.keys().p256dh(), 65);
        validateKey(request.keys().auth(), 16);
        long latest;
        try { latest = matches.highWater("demo"); }
        catch (MatchService.MatchNotFound ignored) { latest = 0; }
        if (!cursors.existsById("demo"))
            cursors.saveAndFlush(new PushDeliveryCursor("demo", latest));
        subscriptions.save(new PushSubscription(hash(request.endpoint()), userId, request.endpoint(),
                request.keys().p256dh(), request.keys().auth()));
    }

    /** Removes only a subscription owned by this account. */
    @Transactional
    public void unsubscribe(UUID userId, String endpoint) {
        subscriptions.findById(hash(endpoint)).filter(value -> value.getUserId().equals(userId))
                .ifPresent(subscriptions::delete);
    }

    /** Returns a snapshot for background delivery without exposing endpoints publicly. */
    public List<PushSubscription> all() { return subscriptions.findAll(); }

    /** Discards an expired endpoint after a push service rejects it permanently. */
    public void removeExpired(String hash) { subscriptions.deleteById(hash); }

    /** Checks a push URL against trusted browser push service hosts. */
    private void validateEndpoint(String endpoint) {
        URI uri;
        try { uri = URI.create(endpoint); }
        catch (IllegalArgumentException error) { throw new IllegalArgumentException("Invalid push endpoint"); }
        String host = uri.getHost();
        if (!"https".equals(uri.getScheme()) || host == null || uri.getUserInfo() != null || uri.getPort() != -1
                || !(host.equals("fcm.googleapis.com") || host.equals("updates.push.services.mozilla.com")
                || host.equals("web.push.apple.com") || host.endsWith(".notify.windows.com")))
            throw new IllegalArgumentException("Unsupported push endpoint");
    }

    /** Checks the browser's uncompressed P-256 key or authentication secret size. */
    private void validateKey(String value, int bytes) {
        try {
            if (Base64.getUrlDecoder().decode(value).length != bytes)
                throw new IllegalArgumentException("Invalid push subscription key");
        } catch (IllegalArgumentException error) { throw new IllegalArgumentException("Invalid push subscription key"); }
    }

    /** Uses a fixed-size identifier instead of indexing a long private endpoint URL. */
    private String hash(String endpoint) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(endpoint.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException error) { throw new IllegalStateException(error); }
    }

    public static class PushUnavailable extends RuntimeException {}
}
