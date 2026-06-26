package com.drishva.engine.content;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;

/**
 * Official YouTube Data API caption fetcher for a creator's OWN videos (docs/CREATOR_DIAGNOSIS.md §6).
 *
 * <p>Robust + timestamped, unlike scraping: {@code captions.list} enumerates the video's tracks and
 * {@code captions.download} returns the SRT, which we parse into {@code {start,end,text}} chunks.
 * Requires the {@code youtube.force-ssl} scope and ownership of the video — so it only applies to the
 * authenticated creator's channel, never competitor videos.
 *
 * <p>Quota note: {@code captions.list} costs 50 units and {@code captions.download} 200, so callers
 * fetch each video once and cache the result.
 */
@Component
public class CaptionsClient {

    private static final Logger log = LoggerFactory.getLogger(CaptionsClient.class);
    private static final String BASE = "https://www.googleapis.com/youtube/v3";

    private final RestClient restClient;
    private final ObjectMapper mapper;

    public CaptionsClient(ObjectMapper mapper) {
        this.restClient = RestClient.builder().baseUrl(BASE).build();
        this.mapper = mapper;
    }

    /**
     * Transcript for the creator's own {@code videoId}, or empty if it has no downloadable captions.
     *
     * @throws CaptionsAuthException if the token lacks the force-ssl scope (caller should stop the
     *     batch and prompt a re-login rather than burn quota on every video).
     */
    public Optional<Transcript> fetchTranscript(String accessToken, String videoId) {
        List<Track> tracks = listCaptions(accessToken, videoId);
        if (tracks.isEmpty()) {
            return Optional.empty();
        }
        Track best = pickBest(tracks);
        String srt = download(accessToken, best.id());
        if (srt == null || srt.isBlank()) {
            return Optional.empty();
        }
        List<Chunk> chunks = parseSrt(srt);
        if (chunks.isEmpty()) {
            return Optional.empty();
        }
        String text = String.join(" ", chunks.stream().map(Chunk::text).toList());
        return Optional.of(new Transcript(text, chunks));
    }

    private List<Track> listCaptions(String accessToken, String videoId) {
        try {
            String body =
                    restClient
                            .get()
                            .uri(b -> b.path("/captions").queryParam("part", "snippet").queryParam("videoId", videoId).build())
                            .header("Authorization", "Bearer " + accessToken)
                            .retrieve()
                            .body(String.class);
            JsonNode items = mapper.readTree(body).path("items");
            List<Track> tracks = new ArrayList<>();
            for (JsonNode item : items) {
                JsonNode s = item.path("snippet");
                tracks.add(
                        new Track(
                                item.path("id").asText(null),
                                s.path("language").asText(""),
                                s.path("trackKind").asText("")));
            }
            return tracks;
        } catch (HttpStatusCodeException e) {
            if (e.getStatusCode().value() == 401 || e.getStatusCode().value() == 403) {
                throw new CaptionsAuthException(
                        "captions.list denied — the creator must re-authorize with youtube.force-ssl", e);
            }
            log.debug("captions.list failed for {}: {}", videoId, e.getStatusText());
            return List.of();
        } catch (Exception e) {
            log.debug("captions.list failed for {}: {}", videoId, e.toString());
            return List.of();
        }
    }

    private String download(String accessToken, String captionId) {
        try {
            return restClient
                    .get()
                    .uri(b -> b.path("/captions/" + captionId).queryParam("tfmt", "srt").build())
                    .header("Authorization", "Bearer " + accessToken)
                    .retrieve()
                    .body(String.class);
        } catch (HttpStatusCodeException e) {
            // 403 here usually means this specific track isn't downloadable (e.g. ASR / contributions
            // disabled) — skip this video rather than aborting the whole batch.
            log.debug("captions.download failed for {}: {}", captionId, e.getStatusText());
            return null;
        } catch (Exception e) {
            log.debug("captions.download failed for {}: {}", captionId, e.toString());
            return null;
        }
    }

    /** Prefer an English standard (human) track, then English ASR, then any standard, then any. */
    static Track pickBest(List<Track> tracks) {
        return tracks.stream()
                .filter(t -> t.language().startsWith("en") && "standard".equals(t.trackKind()))
                .findFirst()
                .or(() -> tracks.stream().filter(t -> t.language().startsWith("en")).findFirst())
                .or(() -> tracks.stream().filter(t -> "standard".equals(t.trackKind())).findFirst())
                .orElse(tracks.get(0));
    }

    /** Parse SRT text into timestamped chunks. */
    static List<Chunk> parseSrt(String srt) {
        List<Chunk> chunks = new ArrayList<>();
        for (String block : srt.replace("\r\n", "\n").split("\n\n+")) {
            String[] lines = block.strip().split("\n");
            if (lines.length < 2) {
                continue;
            }
            int timeLine = lines[0].contains("-->") ? 0 : 1; // line 0 may be the index
            if (timeLine >= lines.length || !lines[timeLine].contains("-->")) {
                continue;
            }
            String[] times = lines[timeLine].split("-->");
            double start = parseSrtTime(times[0].strip());
            double end = times.length > 1 ? parseSrtTime(times[1].strip()) : start;
            StringBuilder text = new StringBuilder();
            for (int i = timeLine + 1; i < lines.length; i++) {
                text.append(lines[i].strip()).append(' ');
            }
            String t = text.toString().strip();
            if (!t.isBlank()) {
                chunks.add(new Chunk(start, end, t));
            }
        }
        return chunks;
    }

    /** "HH:MM:SS,mmm" (or with '.') → seconds. */
    static double parseSrtTime(String s) {
        try {
            String[] hms = s.replace(',', '.').split(":");
            double h = Double.parseDouble(hms[0]);
            double m = Double.parseDouble(hms[1]);
            double sec = Double.parseDouble(hms[2]);
            return Math.round((h * 3600 + m * 60 + sec) * 1000.0) / 1000.0;
        } catch (Exception e) {
            return 0;
        }
    }

    public record Track(String id, String language, String trackKind) {}

    public record Chunk(double start, double end, String text) {}

    public record Transcript(String text, List<Chunk> chunks) {}
}
