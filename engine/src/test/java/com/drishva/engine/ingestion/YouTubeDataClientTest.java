package com.drishva.engine.ingestion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

/** Pure parsing tests for the YouTube Data client — no network or Spring context required. */
class YouTubeDataClientTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void parsesIso8601DurationToSeconds() {
        assertEquals(0, YouTubeDataClient.parseDuration("PT0S"));
        assertEquals(75, YouTubeDataClient.parseDuration("PT1M15S"));
        assertEquals(3661, YouTubeDataClient.parseDuration("PT1H1M1S"));
        assertNull(YouTubeDataClient.parseDuration(null));
        assertNull(YouTubeDataClient.parseDuration("not-a-duration"));
    }

    @Test
    void parsesVideoItem() throws Exception {
        String json =
                """
                {
                  "id": "abc123",
                  "snippet": {
                    "title": "Why Your First Promotion Doesn't Matter",
                    "description": "A talk about career growth.",
                    "publishedAt": "2026-01-15T10:30:00Z",
                    "thumbnails": { "high": { "url": "https://img/hq.jpg" } }
                  },
                  "contentDetails": { "duration": "PT12M30S" }
                }
                """;

        YouTubeDataClient.VideoInfo info = YouTubeDataClient.parseVideo(mapper.readTree(json));

        assertEquals("abc123", info.videoId());
        assertEquals("Why Your First Promotion Doesn't Matter", info.title());
        assertEquals("A talk about career growth.", info.description());
        assertEquals(750, info.durationSeconds());
        assertEquals("https://img/hq.jpg", info.thumbnailUrl());
        assertEquals("2026-01-15T10:30:00Z", info.publishedAt().toString());
    }
}
