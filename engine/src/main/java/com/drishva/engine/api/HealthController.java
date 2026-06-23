package com.drishva.engine.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

/**
 * Thin public surface consumed by the Next.js BFF.
 *
 * <p>V0 exposes only a liveness ping; real endpoints (onboarding, ingestion status, diagnosis)
 * arrive in their own feature PRs.
 */
@RestController
@RequestMapping("/api")
public class HealthController {

    @GetMapping("/ping")
    public Map<String, Object> ping() {
        return Map.of(
                "service", "drishva-engine",
                "status", "ok",
                "time", Instant.now().toString());
    }
}
