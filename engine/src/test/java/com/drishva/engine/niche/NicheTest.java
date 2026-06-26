package com.drishva.engine.niche;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.drishva.engine.niche.YouTubeSearchClient.NicheVideoData;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;

class NicheTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void medianOfOddCount() {
        List<NicheVideoData> data =
                List.of(nv(100L), nv(500L), nv(300L)); // sorted: 100,300,500 → median 300
        assertEquals(300.0, NicheIngestionService.medianViews(data), 0.001);
    }

    @Test
    void medianOfEvenCountAveragesMiddleTwo() {
        List<NicheVideoData> data = List.of(nv(100L), nv(200L), nv(300L), nv(500L)); // (200+300)/2
        assertEquals(250.0, NicheIngestionService.medianViews(data), 0.001);
    }

    @Test
    void medianIgnoresNullViews() {
        List<NicheVideoData> data = List.of(nv(100L), nv(null), nv(300L));
        assertEquals(200.0, NicheIngestionService.medianViews(data), 0.001);
    }

    @Test
    void parsesVideoStatsAndDuration() throws Exception {
        String json =
                """
                {
                  "id": "abc123",
                  "snippet": {"channelId": "UCx", "channelTitle": "Rival", "title": "How I 10x'd",
                              "publishedAt": "2025-01-02T00:00:00Z"},
                  "contentDetails": {"duration": "PT10M30S"},
                  "statistics": {"viewCount": "12345", "likeCount": "678", "commentCount": "90"}
                }
                """;
        NicheVideoData d = YouTubeSearchClient.parseVideoData(mapper.readTree(json));
        assertEquals("abc123", d.videoId());
        assertEquals("Rival", d.channelTitle());
        assertEquals(12345L, d.views());
        assertEquals(630, d.durationSeconds()); // 10m30s
    }

    @Test
    void missingStatisticsParseToNull() throws Exception {
        String json = "{\"id\":\"x\",\"snippet\":{\"title\":\"t\"},\"statistics\":{}}";
        NicheVideoData d = YouTubeSearchClient.parseVideoData(mapper.readTree(json));
        assertNull(d.views());
    }

    private static NicheVideoData nv(Long views) {
        return new NicheVideoData("id", "ch", "Channel", "title", null, null, views, null, null, null);
    }
}
