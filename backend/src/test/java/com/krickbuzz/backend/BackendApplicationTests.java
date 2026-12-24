package com.krickbuzz.backend;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {"JWT_SECRET=test-only-jwt-secret-32-bytes-minimum-123456", "match.simulator.enabled=false", "ai.commentary.enabled=false"})
class BackendApplicationTests {

	@Test
	void contextLoads() {
	}

}
