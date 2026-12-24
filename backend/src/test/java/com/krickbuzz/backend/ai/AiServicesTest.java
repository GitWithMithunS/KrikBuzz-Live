package com.krickbuzz.backend.ai;

import com.krickbuzz.backend.ai.exception.AiUnavailableException;
import com.krickbuzz.backend.ai.provider.AiProvider;
import com.krickbuzz.backend.ai.provider.AiProviderException;
import com.krickbuzz.backend.ai.provider.AiRequest;
import com.krickbuzz.backend.ai.service.AiRouter;
import com.krickbuzz.backend.ai.service.AiServices;

import static org.junit.jupiter.api.Assertions.*;
import java.time.Duration;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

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
        assertEquals("Delivery 7: four runs", services().commentary(new AiServices.BallFacts("demo", 7, "four runs")).join().text());
    }

    @Test
    void answerUsesDatabaseDerivedFallback() {
        assertEquals("12 runs", services().ask(new AiServices.MatchFacts("demo", "over 2: 12 runs", "12 runs"), "How many?"));
        assertEquals("The available match data cannot answer that question.",
                services().ask(new AiServices.MatchFacts("demo", "", ""), "Who won?"));
    }

    @Test
    void uncertainModerationFailsClosed() {
        assertThrows(AiUnavailableException.class, () -> services().moderate("hello fans"));
        assertEquals(AiServices.Moderation.REJECT, services().moderate("kill yourself"));
    }
}
