package com.krickbuzz.backend.push.service;

import java.util.Base64;
import java.util.UUID;
import com.krickbuzz.backend.match.service.MatchService;
import com.krickbuzz.backend.push.dto.PushSubscriptionRequest;
import com.krickbuzz.backend.push.entity.PushSubscription;
import com.krickbuzz.backend.push.repository.PushDeliveryCursorRepository;
import com.krickbuzz.backend.push.repository.PushSubscriptionRepository;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PushSubscriptionServiceTest {
    private final PushSubscriptionRepository subscriptions = mock(PushSubscriptionRepository.class);
    private final PushDeliveryCursorRepository cursors = mock(PushDeliveryCursorRepository.class);
    private final MatchService matches = mock(MatchService.class);
    private final PushSender sender = mock(PushSender.class);
    private final PushSubscriptionService service = new PushSubscriptionService(subscriptions, cursors, matches, sender);

    /** Saves a browser subscription and baselines old deliveries before future wickets. */
    @Test
    void subscribesWithValidBrowserKeys() {
        when(sender.enabled()).thenReturn(true);
        when(matches.highWater("demo")).thenReturn(12L);
        service.subscribe(UUID.randomUUID(), request("https://fcm.googleapis.com/fcm/send/example"));
        verify(subscriptions).save(any(PushSubscription.class));
        verify(cursors).saveAndFlush(any());
    }

    /** Rejects arbitrary URLs so users cannot make the server call private hosts. */
    @Test
    void rejectsUntrustedPushEndpoints() {
        when(sender.enabled()).thenReturn(true);
        assertThrows(IllegalArgumentException.class,
                () -> service.subscribe(UUID.randomUUID(), request("https://127.0.0.1/private")));
        verifyNoInteractions(subscriptions, cursors, matches);
    }

    /** Does not accept subscriptions while the operator has not configured VAPID. */
    @Test
    void requiresServerConfiguration() {
        assertThrows(PushSubscriptionService.PushUnavailable.class,
                () -> service.subscribe(UUID.randomUUID(), request("https://fcm.googleapis.com/fcm/send/example")));
    }

    /** Builds syntactically valid browser key material for request tests. */
    private PushSubscriptionRequest request(String endpoint) {
        byte[] key = new byte[65];
        key[0] = 4;
        return new PushSubscriptionRequest(endpoint, new PushSubscriptionRequest.Keys(
                Base64.getUrlEncoder().withoutPadding().encodeToString(key),
                Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[16])));
    }
}
