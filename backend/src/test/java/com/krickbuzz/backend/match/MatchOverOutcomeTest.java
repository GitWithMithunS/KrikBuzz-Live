package com.krickbuzz.backend.match;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import com.krickbuzz.backend.match.repository.MatchRepository;
import com.krickbuzz.backend.match.service.MatchService;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

class MatchOverOutcomeTest {
    /** Settles a started over even when an innings ends before six legal balls. */
    @Test
    void completesMidOverAndVoidsUnplayedFutureOver() {
        MatchRepository repository = mock(MatchRepository.class);
        MatchService service = new MatchService(repository, mock(ApplicationEventPublisher.class));
        when(repository.overData("demo", 1, 2, 4))
                .thenReturn(new MatchRepository.OverData(true, true, true, 8, 27));
        when(repository.overData("demo", 1, 2, 5))
                .thenReturn(new MatchRepository.OverData(false, true, true, 0, 0));
        when(repository.overData("demo", 1, 2, 3))
                .thenReturn(new MatchRepository.OverData(true, false, false, 4, 20));
        assertEquals(new MatchService.OverOutcome("COMPLETE", 8), service.overOutcome("demo", 1, 2, 4));
        assertEquals(new MatchService.OverOutcome("VOID", 0), service.overOutcome("demo", 1, 2, 5));
        assertEquals(new MatchService.OverOutcome("PENDING", 0), service.overOutcome("demo", 1, 2, 3));
    }
}
