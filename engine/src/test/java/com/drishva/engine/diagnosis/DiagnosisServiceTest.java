package com.drishva.engine.diagnosis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class DiagnosisServiceTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void stripsMarkdownFencesAroundJson() throws Exception {
        String fenced = "```json\n{\"blindSpot\":\"you are a career creator\"}\n```";
        String extracted = DiagnosisService.extractJson(fenced);
        assertEquals(
                "you are a career creator", mapper.readTree(extracted).path("blindSpot").asText());
    }

    @Test
    void extractsJsonFromSurroundingProse() throws Exception {
        String noisy = "Here is the diagnosis: {\"blindSpot\":\"x\"} — hope it helps!";
        assertEquals("x", mapper.readTree(DiagnosisService.extractJson(noisy)).path("blindSpot").asText());
    }

    @Test
    void blankInputYieldsEmptyObject() {
        assertEquals("{}", DiagnosisService.extractJson("  "));
        assertTrue(DiagnosisService.extractJson(null).equals("{}"));
    }
}
