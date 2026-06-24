package com.drishva.engine.ingestion;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriBuilder;

/**
 * Client over the YouTube Analytics API v2 (targeted {@code reports.query}).
 *
 * <p>Returns per-video aggregate metrics (views, watch time, average view %/duration, subscribers).
 * Thumbnail impressions + CTR are "reach reports" only available via the bulk Reporting API and are
 * intentionally out of scope here. Row parsing is extracted to a static method for unit testing.
 */
@Component
public class YouTubeAnalyticsClient {

    private static final String BASE = "https://youtubeanalytics.googleapis.com/v2";
    private static final String METRICS =
            "views,estimatedMinutesWatched,averageViewDuration,averageViewPercentage,"
                    + "subscribersGained,subscribersLost";

    private final RestClient restClient;
    private final ObjectMapper mapper;

    public YouTubeAnalyticsClient(ObjectMapper mapper) {
        this.restClient = RestClient.builder().baseUrl(BASE).build();
        this.mapper = mapper;
    }

    /** Per-video aggregate metrics for the authorized channel over the date range. */
    public List<VideoMetrics> queryVideoMetrics(
            String accessToken, LocalDate startDate, LocalDate endDate, int maxResults) {
        JsonNode root =
                get(
                        b ->
                                b.path("/reports")
                                        .queryParam("ids", "channel==MINE")
                                        .queryParam("startDate", startDate.toString())
                                        .queryParam("endDate", endDate.toString())
                                        .queryParam("metrics", METRICS)
                                        .queryParam("dimensions", "video")
                                        .queryParam("sort", "-views")
                                        .queryParam("maxResults", maxResults)
                                        .build(),
                        accessToken);
        return parseVideoMetrics(root);
    }

    private JsonNode get(Function<UriBuilder, URI> uriFunction, String accessToken) {
        try {
            String body =
                    restClient
                            .get()
                            .uri(uriFunction)
                            .header("Authorization", "Bearer " + accessToken)
                            .retrieve()
                            .body(String.class);
            return mapper.readTree(body);
        } catch (Exception e) {
            throw new YouTubeApiException("YouTube Analytics API call failed", e);
        }
    }

    // ── parsing (unit-testable) ──────────────────────────────────────────────

    static List<VideoMetrics> parseVideoMetrics(JsonNode root) {
        List<VideoMetrics> out = new ArrayList<>();
        JsonNode headers = root.path("columnHeaders");
        JsonNode rows = root.path("rows");
        if (!headers.isArray() || !rows.isArray()) {
            return out;
        }
        Map<String, Integer> idx = new HashMap<>();
        for (int i = 0; i < headers.size(); i++) {
            idx.put(headers.get(i).path("name").asText(), i);
        }
        for (JsonNode row : rows) {
            out.add(
                    new VideoMetrics(
                            text(row, idx, "video"),
                            longAt(row, idx, "views"),
                            longAt(row, idx, "estimatedMinutesWatched"),
                            (int) longAt(row, idx, "averageViewDuration"),
                            doubleAt(row, idx, "averageViewPercentage"),
                            (int) longAt(row, idx, "subscribersGained"),
                            (int) longAt(row, idx, "subscribersLost")));
        }
        return out;
    }

    private static String text(JsonNode row, Map<String, Integer> idx, String col) {
        Integer i = idx.get(col);
        return i == null ? null : row.get(i).asText();
    }

    private static long longAt(JsonNode row, Map<String, Integer> idx, String col) {
        Integer i = idx.get(col);
        return i == null ? 0L : row.get(i).asLong();
    }

    private static double doubleAt(JsonNode row, Map<String, Integer> idx, String col) {
        Integer i = idx.get(col);
        return i == null ? 0.0 : row.get(i).asDouble();
    }

    public record VideoMetrics(
            String videoId,
            long views,
            long estimatedMinutesWatched,
            int averageViewDurationSeconds,
            double averageViewPercentage,
            int subscribersGained,
            int subscribersLost) {}
}
