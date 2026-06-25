package com.drishva.engine.diagnosis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.drishva.engine.diagnosis.PerformanceAnalyzer.VideoMetric;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PerformanceAnalyzerTest {

    /** Metric with an irrelevant title (most tests only care about the numbers). */
    private static VideoMetric vm(double views, double retention, double subs) {
        return new VideoMetric("untitled", views, retention, subs, null);
    }

    @Test
    void computesThemeLiftVersusChannelBaseline() {
        // Channel: 4 videos, average views = (100 + 300 + 50 + 150) / 4 = 150.
        VideoMetric career1 = vm(300, 60, 20);
        VideoMetric career2 = vm(150, 50, 10);
        VideoMetric investing1 = vm(100, 40, 5);
        VideoMetric investing2 = vm(50, 30, 1);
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
        VideoMetric a1 = vm(100, 40, 5);
        VideoMetric a2 = vm(200, 50, 10);
        VideoMetric rare = vm(999, 90, 99);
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
        VideoMetric huge1 = vm(1000, 50, 10);
        VideoMetric huge2 = vm(1000, 50, 10);
        VideoMetric near1 = vm(600, 50, 10);
        VideoMetric near2 = vm(600, 50, 10);
        // Untagged background videos pull the baseline down so the two themes aren't symmetric.
        VideoMetric bg1 = vm(100, 50, 10);
        VideoMetric bg2 = vm(100, 50, 10);
        VideoMetric bg3 = vm(100, 50, 10);
        VideoMetric bg4 = vm(100, 50, 10);
        List<VideoMetric> all =
                List.of(huge1, huge2, near1, near2, bg1, bg2, bg3, bg4); // baseline avg = 450
        Map<String, List<VideoMetric>> byTheme =
                Map.of("huge", List.of(huge1, huge2), "near", List.of(near1, near2));

        ChannelAnalysis a = PerformanceAnalyzer.compute("Test", 8, all, byTheme, 2);

        // huge: +122% vs baseline; near: +33% → huge leads.
        assertEquals("huge", a.themes().get(0).label());
    }

    @Test
    void reportsTopVideosAndTitleSignals() {
        VideoMetric q1 = new VideoMetric("Why nobody talks about this?", 1000, 50, 10, null);
        VideoMetric q2 = new VideoMetric("How I did it?", 800, 50, 10, null);
        VideoMetric plain1 = new VideoMetric("My weekly update", 100, 50, 10, null);
        VideoMetric plain2 = new VideoMetric("Some thoughts", 100, 50, 10, null);
        List<VideoMetric> all = List.of(q1, q2, plain1, plain2);

        ChannelAnalysis a = PerformanceAnalyzer.compute("Test", 4, all, Map.of(), 2);

        // Best performer surfaces first.
        assertEquals("Why nobody talks about this?", a.topVideos().get(0).title());
        // Question-mark titles (avg 900) vastly outperform non-question titles (avg 100).
        ChannelAnalysis.TitleSignal q =
                a.titleSignals().stream()
                        .filter(s -> s.pattern().equals("question mark"))
                        .findFirst()
                        .orElseThrow();
        assertTrue(q.liftPct() > 0);
        assertEquals(900.0, q.avgViewsWith(), 0.001);
    }
}
