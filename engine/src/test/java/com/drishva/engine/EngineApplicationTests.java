package com.drishva.engine;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.drishva.engine.llm.LlmClient;
import com.drishva.engine.llm.NoopLlmClient;
import org.junit.jupiter.api.Test;

/**
 * V0 scaffold smoke test that does not require a database context.
 *
 * <p>Full {@code @SpringBootTest} context + repository tests arrive with their feature PRs (using
 * Testcontainers for Postgres + pgvector).
 */
class EngineApplicationTests {

	@Test
	void noopLlmClientReturnsStubResponse() {
		LlmClient client = new NoopLlmClient();
		LlmClient.LlmResponse response = client.complete(LlmClient.LlmRequest.of("system", "hello"));
		assertNotNull(response);
		assertNotNull(response.text());
	}
}
