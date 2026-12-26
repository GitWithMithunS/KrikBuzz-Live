package com.krickbuzz.backend.push.service;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import com.krickbuzz.backend.match.service.MatchService;
import com.krickbuzz.backend.push.entity.PushDeliveryCursor;
import com.krickbuzz.backend.push.entity.PushSubscription;
import com.krickbuzz.backend.push.repository.PushDeliveryCursorRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class WicketPushCoordinatorTest {
    /** Sends only wicket balls and advances the durable cursor after the scan. */
    @Test
    void scansCommittedWicketsWithoutSendingDotBalls() throws Exception {
        MatchService matches = mock(MatchService.class);
        PushSubscriptionService subscriptions = mock(PushSubscriptionService.class);
        PushDeliveryCursorRepository cursors = mock(PushDeliveryCursorRepository.class);
        PushSender sender = mock(PushSender.class);
        ObjectMapper json = mock(ObjectMapper.class);
        PushDeliveryCursor cursor = new PushDeliveryCursor("demo", 10);
        PushSubscription listener = mock(PushSubscription.class);
        when(matches.highWater("demo")).thenReturn(12L);
        when(cursors.findById("demo")).thenReturn(Optional.of(cursor));
        when(subscriptions.all()).thenReturn(List.of(listener));
        when(matches.ballRange("demo", 10, 12, 256)).thenReturn(List.of(
                Map.of("seq", 11L, "wicket", false),
                Map.of("seq", 12L, "wicket", true, "score", Map.of("runs", 99, "wickets", 2),
                        "innings", 1, "over", 8, "cycle", 1)));
        when(json.writeValueAsString(any())).thenReturn("{\"title\":\"Wicket!\"}");
        when(sender.send(any(), anyString())).thenReturn(PushSender.Result.SENT);
        WicketPushCoordinator coordinator = new WicketPushCoordinator(matches, subscriptions, cursors,
                sender, json, new SimpleMeterRegistry());
        try {
            coordinator.scan();
            verify(sender, times(1)).send(listener, "{\"title\":\"Wicket!\"}");
            assertEquals(12L, cursor.getLastSeq());
            verify(cursors, times(2)).save(cursor);
        } finally { coordinator.shutdown(); }
    }
}
