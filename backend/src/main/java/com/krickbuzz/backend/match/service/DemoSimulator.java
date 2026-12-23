package com.krickbuzz.backend.match.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Configuration
@EnableScheduling
class MatchSchedulingConfiguration {}

@Component
@ConditionalOnProperty(name = "match.simulator.enabled", havingValue = "true", matchIfMissing = true)
public class DemoSimulator {
    private final MatchService matches;
    public DemoSimulator(MatchService matches) { this.matches = matches; }

    /** Commits the next simulated delivery on the configured cadence. */
    @Scheduled(fixedRateString = "${match.simulator.period-ms:2000}", initialDelay = 0)
    public void tick() { matches.tick(); }
}
