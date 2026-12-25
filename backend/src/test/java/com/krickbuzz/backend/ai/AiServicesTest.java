package com.krickbuzz.backend.ai;

import com.krickbuzz.backend.ai.exception.AiUnavailableException;
import com.krickbuzz.backend.ai.provider.AiProvider;
import com.krickbuzz.backend.ai.provider.AiProviderException;
import com.krickbuzz.backend.ai.provider.AiRequest;
import com.krickbuzz.backend.ai.service.AiRouter;
import com.krickbuzz.backend.ai.service.AiServices;
import com.krickbuzz.backend.ai.service.MatchQuestionTools;
import com.krickbuzz.backend.match.dto.MatchFacts;
import com.krickbuzz.backend.match.service.MatchService;

import static org.junit.jupiter.api.Assertions.*;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.*;

class AiServicesTest {
    private AiServices services() {
        AiProvider down = new AiProvider() {
            public String name() { return "down"; }
            public String complete(AiRequest request) { throw new AiProviderException(false, new RuntimeException("down")); }
        };
        return new AiServices(new AiRouter(down, down, true, 3, Duration.ofSeconds(30), new SimpleMeterRegistry()),
                Runnable::run, new SimpleMeterRegistry());
    }

    @Test
    void commentaryUsesDeliveryOnlyWhenProvidersFail() {
        var result = services().commentary(new AiServices.BallFacts("demo", 7, 1, 1, 1, 4, 0, 0, 0, 0, 0, 4, false, null)).join();
        assertEquals("TEMPLATE", result.source());
        assertTrue(result.text().contains("Four"));
        assertFalse(result.text().contains("Delivery 7"));
    }

    @Test
    void rawModelEchoFallsBackToNarrativeButValidBroadcastLineIsAccepted() {
        AiRouter router = mock(AiRouter.class);
        AiServices ai = new AiServices(router, Runnable::run, new SimpleMeterRegistry());
        var facts = new AiServices.BallFacts("demo", 8, 1, 1, 2, 1, 0, 0, 0, 0, 0, 1, false, null);
        when(router.complete(org.mockito.ArgumentMatchers.any())).thenReturn("Delivery 8: innings 1, over 1, ball 2, batter runs 1, total runs 1.");
        assertEquals("TEMPLATE", ai.commentary(facts).join().source());
        when(router.complete(org.mockito.ArgumentMatchers.any())).thenReturn("The batter guides it into a gap and hurries through for a single.");
        assertEquals("AI", ai.commentary(facts).join().source());
    }

    @Test
    void answerUsesDatabaseDerivedFallback() {
        MatchService matches = mock(MatchService.class);
        when(matches.facts("demo", null)).thenReturn(new MatchFacts("demo", 1, "T20", "LIVE", "",
                "Krickbuzz A", "Krickbuzz B", List.of(Map.of("battingTeam", "Krickbuzz A",
                "runs", 12, "wickets", 0, "overs", "2.0")), List.of()));
        assertEquals("Match analysis is temporarily unavailable. Krickbuzz A is 12/0 after 2.0 overs.",
                services().ask(new MatchQuestionTools(matches, "demo", null), "How many runs?"));
    }

    @Test
    void answerReturnsTheModelsNaturalTextWithoutRewriting() {
        AiRouter router = mock(AiRouter.class);
        AiServices ai = new AiServices(router, Runnable::run, new SimpleMeterRegistry());
        MatchQuestionTools tools = new MatchQuestionTools(mock(MatchService.class), "demo", null);
        when(router.complete(org.mockito.ArgumentMatchers.any())).thenReturn(
                "The chase is looking lively, but a wicket could shift the momentum.");
        assertEquals("The chase is looking lively, but a wicket could shift the momentum.",
                ai.ask(tools, "How is it going?"));
        var request = org.mockito.ArgumentCaptor.forClass(AiRequest.class);
        verify(router).complete(request.capture());
        assertTrue(java.util.Arrays.stream(request.getValue().tools())
                .anyMatch(tool -> tool.getToolDefinition().name().equals("getSelectedMatch")));
    }

    @Test
    void uncertainModerationFailsClosed() {
        assertEquals(AiServices.Moderation.ALLOW, services().moderate("hi"));
        assertEquals(AiServices.Moderation.ALLOW, services().moderate("hey guys"));
        assertEquals(AiServices.Moderation.ALLOW, services().moderate("hello fans"));
        assertThrows(AiUnavailableException.class, () -> services().moderate("hi idiot"));
        assertThrows(AiUnavailableException.class, () -> services().moderate("I disagree with the umpire's call"));
        assertEquals(AiServices.Moderation.REJECT, services().moderate("kill yourself"));
    }
}
