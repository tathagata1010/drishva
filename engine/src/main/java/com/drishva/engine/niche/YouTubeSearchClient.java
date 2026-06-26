package com.drishva.engine.niche;

import com.drishva.engine.ingestion.YouTubeApiException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriBuilder;

/**
 * Reads PUBLIC YouTube data for the creator's niche: search results on their themes and the recent
 * uploads of competitor seed channels. Uses the creator's own OAuth token ({@code youtube.readonly}
 * already covers public reads). Parsing is in static methods so it is unit-testable without network.
 *
 * <p>Quota note: {@code search.list} costs 100 units/call; {@code videos.list}/{@code channels.list}
 * cost 1. Callers keep the number of searches small and batch id lookups 50 at a time.
 */
@Component
public class YouTubeSearchClient {

    private static final String BASE = "https://www.googleapis.com/youtube/v3";
    private static final int BATCH = 50;

    private final RestClient restClient;
    private final ObjectMapper mapper;

    public YouTubeSearchClient(ObjectMapper mapper) {
        this.restClient = RestClient.builder().baseUrl(BASE).build();
        this.mapper = mapper;
    }

    /** Most-viewed video ids matching {@code query} (order=viewCount surfaces niche outliers). */
    public List<String> searchVideoIds(String accessToken, String query, int max) {
        JsonNode root =
                get(
                        b ->
                                b.path("/search")
                                        .queryParam("part", "id")
                                        .queryParam("type", "video")
                                        .queryParam("order", "viewCount")
                                        .queryParam("maxResults", Math.min(max, BATCH))
                                        .queryParam("q", query)
                                        .build(),
                        accessToken);
        List<String> ids = new ArrayList<>();
        for (JsonNode item : root.path("items")) {
            String id = item.path("id").path("videoId").asText(null);
            if (id != null) {
                ids.add(id);
            }
        }
        return ids;
    }

    /** Public stats + snippet for the given video ids (batched 50 per request). */
    public List<NicheVideoData> getVideoData(String accessToken, List<String> ids) {
        List<NicheVideoData> out = new ArrayList<>();
        for (int i = 0; i < ids.size(); i += BATCH) {
            List<String> batch = ids.subList(i, Math.min(i + BATCH, ids.size()));
            String idParam = String.join(",", batch);
            JsonNode root =
                    get(
                            b ->
                                    b.path("/videos")
                                            .queryParam("part", "snippet,statistics,contentDetails")
                                            .queryParam("maxResults", BATCH)
                                            .queryParam("id", idParam)
                                            .build(),
                            accessToken);
            for (JsonNode item : root.path("items")) {
                out.add(parseVideoData(item));
            }
        }
        return out;
    }

    /** Resolve a channel reference (handle like {@code @name} or a {@code UC...} id) to its uploads. */
    public Optional<String> getUploadsPlaylist(String accessToken, String channelRef) {
        boolean handle = channelRef.startsWith("@");
        JsonNode root =
                get(
                        b -> {
                            b.path("/channels").queryParam("part", "contentDetails");
                            if (handle) {
                                b.queryParam("forHandle", channelRef);
                            } else {
                                b.queryParam("id", channelRef);
                            }
                            return b.build();
                        },
                        accessToken);
        JsonNode items = root.path("items");
        if (!items.isArray() || items.isEmpty()) {
            return Optional.empty();
        }
        String uploads =
                items.get(0).path("contentDetails").path("relatedPlaylists").path("uploads").asText(null);
        return Optional.ofNullable(uploads);
    }

    /** Recent video ids from a playlist (newest first), capped at {@code max}. */
    public List<String> listPlaylistVideoIds(String accessToken, String playlistId, int max) {
        JsonNode root =
                get(
                        b ->
                                b.path("/playlistItems")
                                        .queryParam("part", "contentDetails")
                                        .queryParam("maxResults", Math.min(max, BATCH))
                                        .queryParam("playlistId", playlistId)
                                        .build(),
                        accessToken);
        List<String> ids = new ArrayList<>();
        for (JsonNode item : root.path("items")) {
            String id = item.path("contentDetails").path("videoId").asText(null);
            if (id != null) {
                ids.add(id);
                if (ids.size() >= max) {
                    break;
                }
            }
        }
        return ids;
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
            throw new YouTubeApiException("YouTube Search/Data API call failed", e);
        }
    }

    // ── parsing (unit-testable) ──────────────────────────────────────────────

    static NicheVideoData parseVideoData(JsonNode item) {
        String id = item.path("id").asText(null);
        JsonNode snippet = item.path("snippet");
        JsonNode stats = item.path("statistics");
        String channelId = textOrNull(snippet, "channelId");
        String channelTitle = textOrNull(snippet, "channelTitle");
        String title = textOrNull(snippet, "title");
        String description = textOrNull(snippet, "description");
        Instant publishedAt = parseInstant(textOrNull(snippet, "publishedAt"));
        Integer duration = parseDuration(item.path("contentDetails").path("duration").asText(null));
        return new NicheVideoData(
                id,
                channelId,
                channelTitle,
                title,
                publishedAt,
                duration,
                parseLong(stats, "viewCount"),
                parseLong(stats, "likeCount"),
                parseLong(stats, "commentCount"),
                description);
    }

    private static Long parseLong(JsonNode node, String field) {
        JsonNode v = node.path(field);
        if (v.isMissingNode() || v.isNull()) {
            return null;
        }
        try {
            return Long.parseLong(v.asText());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static Integer parseDuration(String iso8601) {
        if (iso8601 == null || iso8601.isBlank()) {
            return null;
        }
        try {
            return (int) Duration.parse(iso8601).getSeconds();
        } catch (Exception e) {
            return null;
        }
    }

    private static Instant parseInstant(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Instant.parse(value);
        } catch (Exception e) {
            return null;
        }
    }

    private static String textOrNull(JsonNode node, String field) {
        JsonNode v = node.path(field);
        return v.isMissingNode() || v.isNull() ? null : v.asText();
    }

    /** Public video signal pulled from the niche. */
    public record NicheVideoData(
            String videoId,
            String channelId,
            String channelTitle,
            String title,
            Instant publishedAt,
            Integer durationSeconds,
            Long views,
            Long likes,
            Long comments,
            String description) {}
}
