package com.drishva.engine.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.drishva.engine.content.CaptionsClient.Chunk;
import com.drishva.engine.content.CaptionsClient.Track;
import java.util.List;
import org.junit.jupiter.api.Test;

class CaptionsClientTest {

    @Test
    void parsesSrtIntoTimestampedChunks() {
        String srt =
                "1\n"
                        + "00:00:00,500 --> 00:00:02,600\n"
                        + "Welcome back everyone\n\n"
                        + "2\n"
                        + "00:00:02,600 --> 00:00:06,000\n"
                        + "Today we'll discuss\nthe SIP question\n";
        List<Chunk> chunks = CaptionsClient.parseSrt(srt);
        assertEquals(2, chunks.size());
        assertEquals(0.5, chunks.get(0).start(), 0.001);
        assertEquals(2.6, chunks.get(0).end(), 0.001);
        assertEquals("Welcome back everyone", chunks.get(0).text());
        // multi-line cue is joined
        assertEquals("Today we'll discuss the SIP question", chunks.get(1).text());
    }

    @Test
    void parsesSrtTimeWithHoursAndMillis() {
        assertEquals(3723.45, CaptionsClient.parseSrtTime("01:02:03,450"), 0.001);
        assertEquals(62.5, CaptionsClient.parseSrtTime("00:01:02.500"), 0.001);
    }

    @Test
    void prefersEnglishStandardTrack() {
        List<Track> tracks =
                List.of(
                        new Track("a", "es", "standard"),
                        new Track("b", "en", "ASR"),
                        new Track("c", "en", "standard"));
        assertEquals("c", CaptionsClient.pickBest(tracks).id());
    }

    @Test
    void fallsBackToEnglishAsrThenFirst() {
        assertEquals(
                "b",
                CaptionsClient.pickBest(List.of(new Track("a", "es", "standard"), new Track("b", "en", "ASR")))
                        .id());
        assertEquals("a", CaptionsClient.pickBest(List.of(new Track("a", "fr", "ASR"))).id());
    }

    @Test
    void ignoresMalformedBlocks() {
        assertTrue(CaptionsClient.parseSrt("not an srt block").isEmpty());
    }
}
