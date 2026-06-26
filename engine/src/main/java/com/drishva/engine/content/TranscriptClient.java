package com.drishva.engine.content;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Best-effort transcript fetcher for ANY public YouTube video, using the same caption feed the web
 * player uses (no OAuth, works for competitor videos). This is intentionally unofficial: YouTube can
 * change or throttle it, so every method degrades to {@link Optional#empty()} rather than throwing —
 * the diagnosis falls back to titles/descriptions when a transcript is unavailable.
 *
 * <p>Flow: fetch the watch page → locate the {@code captionTracks} caption-track list → pick an
 * English track → download its timed-text XML → strip tags into plain prose.
 */
@Component
public class TranscriptClient {

    private static final Logger log = LoggerFactory.getLogger(TranscriptClient.class);

    private static final String UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/124.0 Safari/537.36";
    private static final Pattern TEXT_TAG = Pattern.compile("<text[^>]*>(.*?)</text>", Pattern.DOTALL);

    private final RestClient http;
    private final ObjectMapper mapper;

    public TranscriptClient(ObjectMapper mapper) {
        this.mapper = mapper;
        this.http = RestClient.builder().build();
    }

    /** Plain-text transcript for {@code videoId}, or empty if it has no captions / fetch fails. */
    public Optional<String> fetch(String videoId) {
        try {
            String watch =
                    http.get()
                            .uri("https://www.youtube.com/watch?v={id}&hl=en", videoId)
                            .header("User-Agent", UA)
                            .header("Accept-Language", "en-US,en;q=0.9")
                            .retrieve()
                            .body(String.class);
            if (watch == null) {
                return Optional.empty();
            }
            Optional<String> baseUrl = captionTrackUrl(watch);
            if (baseUrl.isEmpty()) {
                return Optional.empty();
            }
            String xml =
                    http.get()
                            .uri(baseUrl.get())
                            .header("User-Agent", UA)
                            .retrieve()
                            .body(String.class);
            String text = xmlToText(xml);
            return text.isBlank() ? Optional.empty() : Optional.of(text);
        } catch (Exception e) {
            log.debug("Transcript fetch failed for {}: {}", videoId, e.toString());
            return Optional.empty();
        }
    }

    /** Extract an English (preferred) caption track URL from the watch-page HTML. */
    Optional<String> captionTrackUrl(String html) {
        int idx = html.indexOf("\"captionTracks\":");
        if (idx < 0) {
            return Optional.empty();
        }
        int start = html.indexOf('[', idx);
        int end = html.indexOf(']', start);
        if (start < 0 || end < 0) {
            return Optional.empty();
        }
        try {
            JsonNode tracks = mapper.readTree(html.substring(start, end + 1));
            String fallback = null;
            for (JsonNode track : tracks) {
                String url = track.path("baseUrl").asText(null);
                String lang = track.path("languageCode").asText("");
                if (url == null) {
                    continue;
                }
                if (lang.startsWith("en")) {
                    return Optional.of(url);
                }
                if (fallback == null) {
                    fallback = url;
                }
            }
            return Optional.ofNullable(fallback);
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    /** Strip the timed-text XML into a single plain-text string. */
    static String xmlToText(String xml) {
        if (xml == null || xml.isBlank()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        Matcher m = TEXT_TAG.matcher(xml);
        while (m.find()) {
            String seg = unescape(m.group(1));
            if (!seg.isBlank()) {
                sb.append(seg.trim()).append(' ');
            }
        }
        return sb.toString().trim();
    }

    /** Decode the (sometimes double-encoded) HTML entities found in caption text. */
    static String unescape(String s) {
        String t = s.replace("&amp;", "&");
        t =
                t.replace("&#39;", "'")
                        .replace("&apos;", "'")
                        .replace("&quot;", "\"")
                        .replace("&lt;", "<")
                        .replace("&gt;", ">")
                        .replace("&nbsp;", " ");
        // Numeric decimal entities like &#160;
        Matcher num = Pattern.compile("&#(\\d+);").matcher(t);
        StringBuilder out = new StringBuilder();
        while (num.find()) {
            num.appendReplacement(out, String.valueOf((char) Integer.parseInt(num.group(1))));
        }
        num.appendTail(out);
        return out.toString();
    }
}
