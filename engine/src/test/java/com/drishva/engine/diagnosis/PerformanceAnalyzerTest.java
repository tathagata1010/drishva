package com.drishva.engine.diagnosis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.drishva.engine.diagnosis.PerformanceAnalyzer.VideoMetric;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PerformanceAnalyzerTest {

    @Test
    void computesThemeLiftVersusChannelBaseline() {
        // Channel: 4 videos, average views = (100 + 300 + 50 + 150) / 4 = 150.
        VideoMetric career1 = new VideoMetric(300, 60, 20);
        VideoMetric career2 = new VideoMetric(150, 50, 10);
        VideoMetric investing1 = new VideoMetric(100, 40, 5);
        VideoMetric investing2 = new VideoMetric(50, 30, 1);
        List<VideoMetric> all = List.of(career1, career2, investing1, investing2);
        Map<String, List<VideoMetric>> byTheme =
                Map.of(
                        "career", List.of(career1, career2),
                        "investing", List.of(investing1, investing2));

        ChannelAnalysis a = PerformanceAnalyzer.compute("Test", 4, all, byTheme, 2);

        assertEquals(150.0, a.baseline().avgViews(), 0.001);
        // career avg views = 225 → +50% vs baseline 150; investing avg = 75 → -50%.
        ChannelAnalysis.ThemeCorrelation career =
                a.themes().stream().filter(t -> t.label().equals("career")).findFirst().orElseThrow();
        ChannelAnalysis.ThemeCorrelation investing =
                a.themes().stream().filter(t -> t.label().equals("investing")).findFirst().orElseThrow();
        assertEquals(50.0, career.viewsLiftPct(), 0.001);
        assertEquals(-50.0, investing.viewsLiftPct(), 0.001);
    }

    @Test
    void suppressesThemesBelowMinSample() {
        VideoMetric a1 = new VideoMetric(100, 40, 5);
        VideoMetric a2 = new VideoMetric(200, 50, 10);
        VideoMetric rare = new VideoMetric(999, 90, 99);
        Map<String, List<VideoMetric>> byTheme =
                Map.of(
                        "common", List.of(a1, a2),
                        "rare", List.of(rare)); // only 1 sample → suppressed at minSample=2

        ChannelAnalysis result =
                PerformanceAnalyzer.compute("Test", 3, List.of(a1, a2, rare), byTheme, 2);

        assertTrue(result.themes().stream().anyMatch(t -> t.label().equals("common")));
        assertFalse(result.themes().stream().anyMatch(t -> t.label().equals("rare")));
    }

    @Test
    void flagsThinDataAndHandlesNoAnalytics() {
        ChannelAnalysis none = PerformanceAnalyzer.compute("Test", 5, List.of(), Map.of(), 2);
        assertEquals(0, none.analyzedVideos());
        assertTrue(none.thinData());
    }

    @Test
    void leadsWithTheMostDivergentTheme() {
        VideoMetric huge1 = new VideoMetric(1000, 50, 10);
        VideoMetric huge2 = new VideoMetric(1000, 50, 10);
        VideoMetric near1 = new VideoMetric(600, 50, 10);
        VideoMetric near2 = new VideoMetric(600, 50, 10);
        // Untagged background videos pull the baseline down so the two themes aren't symmetric.
        VideoMetric bg1 = new VideoMetric(100, 50, 10);
        VideoMetric bg2 = new VideoMetric(100, 50, 10);
        VideoMetric bg3 = new VideoMetric(100, 50, 10);
        VideoMetric bg4 = new VideoMetric(100, 50, 10);
        List<VideoMetric> all =
                List.of(huge1, huge2, near1, near2, bg1, bg2, bg3, bg4); // baseline avg = 450
        Map<String, List<VideoMetric>> byTheme =
                Map.of("huge", List.of(huge1, huge2), "near", List.of(near1, near2));

        ChannelAnalysis a = PerformanceAnalyzer.compute("Test", 8, all, byTheme, 2);

        // huge: +122% vs baseline; near: +33% → huge leads.
        assertEquals("huge", a.themes().get(0).label());
    }
}
