package com.drishva.engine.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class TranscriptClientTest {

    private final TranscriptClient client = new TranscriptClient(new ObjectMapper());

    @Test
    void parsesTimedTextXmlIntoProse() {
        String xml =
                "<transcript>"
                        + "<text start=\"0\" dur=\"1.5\">Why nobody talks about this</text>"
                        + "<text start=\"1.5\" dur=\"2\">is the real question&amp;#39;s answer</text>"
                        + "</transcript>";
        String text = TranscriptClient.xmlToText(xml);
        assertTrue(text.startsWith("Why nobody talks about this"));
        assertTrue(text.contains("real question"));
    }

    @Test
    void decodesHtmlEntities() {
        assertEquals("it's \"big\" & bold", TranscriptClient.unescape("it&#39;s &quot;big&quot; &amp; bold"));
    }

    @Test
    void picksEnglishCaptionTrack() {
        String html =
                "junk before \"captionTracks\":[" 
                        + "{\"baseUrl\":\"https://x/api/timedtext?lang=es\",\"languageCode\":\"es\"},"
                        + "{\"baseUrl\":\"https://x/api/timedtext?lang=en\",\"languageCode\":\"en\"}"
                        + "] junk after";
        assertEquals(
                "https://x/api/timedtext?lang=en", client.captionTrackUrl(html).orElseThrow());
    }

    @Test
    void emptyWhenNoCaptions() {
        assertTrue(client.captionTrackUrl("no captions here").isEmpty());
        assertEquals("", TranscriptClient.xmlToText(""));
    }
}
