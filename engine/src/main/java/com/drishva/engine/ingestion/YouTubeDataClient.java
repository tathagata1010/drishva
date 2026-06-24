package com.drishva.engine.ingestion;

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
 * Thin client over the YouTube Data API v3 (channels, playlistItems, videos).
 *
 * <p>Uses a per-call OAuth bearer token (obtained from {@code GoogleTokenService}). Pagination and
 * batching keep quota usage predictable. JSON parsing is extracted to static methods so it can be
 * unit-tested without network access.
 */
@Component
public class YouTubeDataClient {

    private static final String BASE = "https://www.googleapis.com/youtube/v3";
    private static final int PAGE_SIZE = 50;

    private final RestClient restClient;
    private final ObjectMapper mapper;

    public YouTubeDataClient(ObjectMapper mapper) {
        this.restClient = RestClient.builder().baseUrl(BASE).build();
        this.mapper = mapper;
    }

    /** The authorized user's own channel (id, title, uploads playlist). Empty if no channel. */
    public Optional<ChannelInfo> getMyChannel(String accessToken) {
        JsonNode root =
                get(
                        b ->
                                b.path("/channels")
                                        .queryParam("part", "snippet,contentDetails,statistics")
                                        .queryParam("mine", "true")
                                        .build(),
                        accessToken);
        JsonNode items = root.path("items");
        if (!items.isArray() || items.isEmpty()) {
            return Optional.empty();
        }
        JsonNode ch = items.get(0);
        String id = ch.path("id").asText();
        String title = ch.path("snippet").path("title").asText(null);
        String uploads = ch.path("contentDetails").path("relatedPlaylists").path("uploads").asText(null);
        return Optional.of(new ChannelInfo(id, title, uploads));
    }

    /** Video ids from the uploads playlist, newest first, capped at {@code max}. */
    public List<String> listUploadVideoIds(String accessToken, String uploadsPlaylistId, int max) {
        List<String> ids = new ArrayList<>();
        String pageToken = null;
        do {
            final String token = pageToken;
            JsonNode root =
                    get(
                            b -> {
                                b.path("/playlistItems")
                                        .queryParam("part", "contentDetails")
                                        .queryParam("maxResults", PAGE_SIZE)
                                        .queryParam("playlistId", uploadsPlaylistId);
                                if (token != null) {
                                    b.queryParam("pageToken", token);
                                }
                                return b.build();
                            },
                            accessToken);
            for (JsonNode item : root.path("items")) {
                String videoId = item.path("contentDetails").path("videoId").asText(null);
                if (videoId != null) {
                    ids.add(videoId);
                    if (ids.size() >= max) {
                        return ids;
                    }
                }
            }
            pageToken = root.path("nextPageToken").asText(null);
        } while (pageToken != null && !pageToken.isBlank());
        return ids;
    }

    /** Full details for the given video ids (batched 50 per request). */
    public List<VideoInfo> getVideos(String accessToken, List<String> ids) {
        List<VideoInfo> out = new ArrayList<>();
        for (int i = 0; i < ids.size(); i += PAGE_SIZE) {
            List<String> batch = ids.subList(i, Math.min(i + PAGE_SIZE, ids.size()));
            String idParam = String.join(",", batch);
            JsonNode root =
                    get(
                            b ->
                                    b.path("/videos")
                                            .queryParam("part", "snippet,contentDetails,statistics")
                                            .queryParam("maxResults", PAGE_SIZE)
                                            .queryParam("id", idParam)
                                            .build(),
                            accessToken);
            for (JsonNode item : root.path("items")) {
                out.add(parseVideo(item));
            }
        }
        return out;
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
            throw new YouTubeApiException("YouTube Data API call failed", e);
        }
    }

    // ── parsing (unit-testable) ──────────────────────────────────────────────

    static VideoInfo parseVideo(JsonNode item) {
        String id = item.path("id").asText(null);
        JsonNode snippet = item.path("snippet");
        String title = textOrNull(snippet, "title");
        String description = textOrNull(snippet, "description");
        Instant publishedAt = parseInstant(textOrNull(snippet, "publishedAt"));
        String thumbnailUrl = snippet.path("thumbnails").path("high").path("url").asText(null);
        Integer durationSeconds = parseDuration(item.path("contentDetails").path("duration").asText(null));
        return new VideoInfo(id, title, description, publishedAt, durationSeconds, thumbnailUrl, item.toString());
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

    public record ChannelInfo(String channelId, String title, String uploadsPlaylistId) {}

    public record VideoInfo(
            String videoId,
            String title,
            String description,
            Instant publishedAt,
            Integer durationSeconds,
            String thumbnailUrl,
            String raw) {}
}
