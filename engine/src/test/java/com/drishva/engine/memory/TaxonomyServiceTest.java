package com.drishva.engine.memory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Pure parsing/slug tests for the taxonomy service — no LLM or Spring context required. */
class TaxonomyServiceTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void parsesThemesJson() throws Exception {
        String json =
                """
                {"themes":[
                  {"label":"Career Growth","confidence":0.92},
                  {"label":"investing","confidence":0.4}
                ]}
                """;
        List<TaxonomyService.Theme> themes = TaxonomyService.parseThemes(json, mapper);
        assertEquals(2, themes.size());
        assertEquals("career growth", themes.get(0).label());
        assertEquals(0.92, themes.get(0).confidence(), 1e-6);
        assertEquals("investing", themes.get(1).label());
    }

    @Test
    void emptyWhenNoThemes() throws Exception {
        assertTrue(TaxonomyService.parseThemes("{}", mapper).isEmpty());
    }

    @Test
    void parsesThemesWrappedInMarkdownFences() throws Exception {
        String fenced =
                "```json\n{\"themes\":[{\"label\":\"investing\",\"confidence\":0.8}]}\n```";
        List<TaxonomyService.Theme> themes = TaxonomyService.parseThemes(fenced, mapper);
        assertEquals(1, themes.size());
        assertEquals("investing", themes.get(0).label());
    }

    @Test
    void parsesBatchKeyedByIndex() throws Exception {
        String json =
                """
                {"videos":[
                  {"index":1,"themes":[{"label":"Investing","confidence":0.9}]},
                  {"index":2,"themes":[{"label":"money psychology","confidence":0.7}]}
                ]}
                """;
        var byIndex = TaxonomyService.parseBatch(json, mapper);
        assertEquals(2, byIndex.size());
        assertEquals("investing", byIndex.get(1).get(0).label());
        assertEquals("money psychology", byIndex.get(2).get(0).label());
    }

    @Test
    void slugifyNormalizes() {
        assertEquals("career-growth", TaxonomyService.slugify("Career Growth"));
        assertEquals("salary-progression", TaxonomyService.slugify("  Salary   Progression!  "));
        assertEquals("20-lakhs", TaxonomyService.slugify("₹20 Lakhs"));
    }
}
