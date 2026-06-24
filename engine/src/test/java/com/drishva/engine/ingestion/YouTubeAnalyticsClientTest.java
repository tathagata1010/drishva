package com.drishva.engine.ingestion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Pure parsing tests for the YouTube Analytics client — no network or Spring context required. */
class YouTubeAnalyticsClientTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void parsesReportRowsByColumnName() throws Exception {
        // Columns intentionally out of request order to prove name-based mapping.
        String json =
                """
                {
                  "columnHeaders": [
                    {"name": "video"},
                    {"name": "subscribersGained"},
                    {"name": "views"},
                    {"name": "estimatedMinutesWatched"},
                    {"name": "averageViewDuration"},
                    {"name": "averageViewPercentage"},
                    {"name": "subscribersLost"}
                  ],
                  "rows": [
                    ["vid123", 12, 5000, 8000, 540, 46.7, 2]
                  ]
                }
                """;

        List<YouTubeAnalyticsClient.VideoMetrics> metrics =
                YouTubeAnalyticsClient.parseVideoMetrics(mapper.readTree(json));

        assertEquals(1, metrics.size());
        YouTubeAnalyticsClient.VideoMetrics m = metrics.get(0);
        assertEquals("vid123", m.videoId());
        assertEquals(5000, m.views());
        assertEquals(8000, m.estimatedMinutesWatched());
        assertEquals(540, m.averageViewDurationSeconds());
        assertTrue(Math.abs(46.7 - m.averageViewPercentage()) < 1e-6);
        assertEquals(12, m.subscribersGained());
        assertEquals(2, m.subscribersLost());
    }

    @Test
    void returnsEmptyWhenNoRows() throws Exception {
        String json = """
                { "columnHeaders": [{"name":"video"}] }
                """;
        assertTrue(YouTubeAnalyticsClient.parseVideoMetrics(mapper.readTree(json)).isEmpty());
    }
}
