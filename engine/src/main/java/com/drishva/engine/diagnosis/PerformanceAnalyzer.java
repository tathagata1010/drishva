package com.drishva.engine.diagnosis;

import com.drishva.engine.auth.Creator;
import com.drishva.engine.auth.CreatorRepository;
import com.drishva.engine.ingestion.Video;
import com.drishva.engine.ingestion.VideoRepository;
import com.drishva.engine.ingestion.VideoStats;
import com.drishva.engine.ingestion.VideoStatsRepository;
import com.drishva.engine.memory.Topic;
import com.drishva.engine.memory.TopicRepository;
import com.drishva.engine.memory.VideoTopic;
import com.drishva.engine.memory.VideoTopicRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Computes the theme→performance correlations behind every Diagnosis claim.
 *
 * <p>For each content theme we compare the average views / retention / subscribers of videos tagged
 * with that theme against the channel-wide baseline, and express the difference as a percentage
 * lift. Themes backed by fewer than {@code min-sample} videos are suppressed rather than reported
 * with false confidence (docs/CREATOR_DIAGNOSIS.md §5c). The math is intentionally deterministic so
 * the LLM narrates real numbers instead of inventing them.
 */
@Service
public class PerformanceAnalyzer {

    private final CreatorRepository creatorRepository;
    private final VideoRepository videoRepository;
    private final VideoStatsRepository statsRepository;
    private final VideoTopicRepository videoTopicRepository;
    private final TopicRepository topicRepository;
    private final int minSample;
    private final double minConfidence;

    public PerformanceAnalyzer(
            CreatorRepository creatorRepository,
            VideoRepository videoRepository,
            VideoStatsRepository statsRepository,
            VideoTopicRepository videoTopicRepository,
            TopicRepository topicRepository,
            @Value("${drishva.diagnosis.min-sample:2}") int minSample,
            @Value("${drishva.diagnosis.min-confidence:0.5}") double minConfidence) {
        this.creatorRepository = creatorRepository;
        this.videoRepository = videoRepository;
        this.statsRepository = statsRepository;
        this.videoTopicRepository = videoTopicRepository;
        this.topicRepository = topicRepository;
        this.minSample = minSample;
        this.minConfidence = minConfidence;
    }

    /** A single video's three correlated metrics. */
    /** A single video's title plus the three correlated metrics. */
    public record VideoMetric(
            String title, double views, double retentionPct, double subs, Integer durationSeconds) {}

    @Transactional(readOnly = true)
    public ChannelAnalysis analyze(UUID creatorId) {
        Creator creator = creatorRepository.findById(creatorId).orElse(null);
        String channelTitle = creator == null ? "" : nullToEmpty(creator.getChannelTitle());

        List<Video> videos = videoRepository.findByCreatorId(creatorId);

        // Latest analytics row per video; videos without analytics are excluded from the math.
        Map<UUID, VideoMetric> metricByVideo = new HashMap<>();
        for (Video v : videos) {
            statsRepository
                    .findFirstByVideoIdOrderByCapturedAtDesc(v.getId())
                    .ifPresent(s -> metricByVideo.put(v.getId(), toMetric(v, s)));
        }

        List<VideoMetric> analyzed = new ArrayList<>(metricByVideo.values());

        // Map topicId → label, then group each tagged video's metrics under its theme labels.
        Map<UUID, String> labels = new HashMap<>();
        for (Topic t : topicRepository.findByCreatorId(creatorId)) {
            labels.put(t.getId(), t.getLabel());
        }
        Map<String, List<VideoMetric>> byTheme = new HashMap<>();
        if (!metricByVideo.isEmpty()) {
            for (VideoTopic vt : videoTopicRepository.findByVideoIdIn(metricByVideo.keySet())) {
                if (vt.getConfidence() != null && vt.getConfidence().doubleValue() < minConfidence) {
                    continue;
                }
                String label = labels.get(vt.getTopicId());
                VideoMetric metric = metricByVideo.get(vt.getVideoId());
                if (label == null || metric == null) {
                    continue;
                }
                byTheme.computeIfAbsent(label, k -> new ArrayList<>()).add(metric);
            }
        }

        return compute(channelTitle, videos.size(), analyzed, byTheme, minSample);
    }

    /**
     * Pure correlation core: given every analyzed video's metrics and the metrics grouped by theme,
     * compute the channel baseline and each theme's lift versus it. No I/O — fully testable.
     */
    static ChannelAnalysis compute(
            String channelTitle,
            int totalVideos,
            List<VideoMetric> analyzed,
            Map<String, List<VideoMetric>> byTheme,
            int minSample) {

        if (analyzed.isEmpty()) {
            return new ChannelAnalysis(
                    channelTitle,
                    totalVideos,
                    0,
                    true,
                    new ChannelAnalysis.Baseline(0, 0, 0),
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of());
        }

        ChannelAnalysis.Baseline baseline =
                new ChannelAnalysis.Baseline(
                        avg(analyzed, VideoMetric::views),
                        avg(analyzed, VideoMetric::retentionPct),
                        avg(analyzed, VideoMetric::subs));

        List<ChannelAnalysis.ThemeCorrelation> themes = new ArrayList<>();
        for (Map.Entry<String, List<VideoMetric>> e : byTheme.entrySet()) {
            List<VideoMetric> list = e.getValue();
            if (list.size() < minSample) {
                continue; // not enough evidence — suppress rather than overclaim
            }
            double avgViews = avg(list, VideoMetric::views);
            double avgRetention = avg(list, VideoMetric::retentionPct);
            double avgSubs = avg(list, VideoMetric::subs);
            themes.add(
                    new ChannelAnalysis.ThemeCorrelation(
                            e.getKey(),
                            list.size(),
                            round(avgViews),
                            round(avgRetention),
                            round(avgSubs),
                            liftPct(avgViews, baseline.avgViews()),
                            liftPct(avgRetention, baseline.avgRetentionPct()),
                            liftPct(avgSubs, baseline.avgSubsGained())));
        }

        // Most divergent themes first — the diagnosis leads with the biggest gap.
        themes.sort((a, b) -> Double.compare(Math.abs(b.viewsLiftPct()), Math.abs(a.viewsLiftPct())));

        // Best/worst individual videos by views (concrete, citable examples).
        List<VideoMetric> byViews =
                analyzed.stream()
                        .sorted(java.util.Comparator.comparingDouble(VideoMetric::views).reversed())
                        .toList();
        List<ChannelAnalysis.VideoSummary> topVideos = summaries(byViews, 5, false);
        List<ChannelAnalysis.VideoSummary> bottomVideos = summaries(byViews, 5, true);

        List<ChannelAnalysis.TitleSignal> titleSignals = titleSignals(analyzed);

        boolean thinData = analyzed.size() < 10 || themes.isEmpty();
        return new ChannelAnalysis(
                channelTitle,
                totalVideos,
                analyzed.size(),
                thinData,
                baseline,
                themes,
                topVideos,
                bottomVideos,
                titleSignals);
    }

    /** Top or bottom {@code n} videos (by the already views-sorted list) as citable summaries. */
    private static List<ChannelAnalysis.VideoSummary> summaries(
            List<VideoMetric> byViewsDesc, int n, boolean bottom) {
        List<VideoMetric> slice = new ArrayList<>(byViewsDesc);
        if (bottom) {
            java.util.Collections.reverse(slice);
        }
        return slice.stream()
                .limit(n)
                .map(
                        v ->
                                new ChannelAnalysis.VideoSummary(
                                        v.title() == null ? "" : v.title(), round(v.views()), round(v.retentionPct())))
                .toList();
    }

    /** Common title patterns correlated with views (curiosity/number/how-why hooks). */
    static List<ChannelAnalysis.TitleSignal> titleSignals(List<VideoMetric> analyzed) {
        java.util.LinkedHashMap<String, java.util.function.Predicate<String>> patterns =
                new java.util.LinkedHashMap<>();
        patterns.put("question mark", t -> t.contains("?"));
        patterns.put("contains a number", t -> t.matches(".*\\d+.*"));
        patterns.put("how/why hook", t -> t.startsWith("how") || t.startsWith("why"));
        patterns.put(
                "curiosity/negativity",
                t ->
                        containsAny(
                                t, "stop", "never", "mistake", "don't", "worst", "secret", "nobody", "truth"));

        List<ChannelAnalysis.TitleSignal> signals = new ArrayList<>();
        for (var e : patterns.entrySet()) {
            List<VideoMetric> with = new ArrayList<>();
            List<VideoMetric> without = new ArrayList<>();
            for (VideoMetric v : analyzed) {
                String t = v.title() == null ? "" : v.title().toLowerCase();
                (e.getValue().test(t) ? with : without).add(v);
            }
            if (with.isEmpty() || without.isEmpty()) {
                continue; // need both sides to make a comparison
            }
            double avgWith = avg(with, VideoMetric::views);
            double avgWithout = avg(without, VideoMetric::views);
            signals.add(
                    new ChannelAnalysis.TitleSignal(
                            e.getKey(),
                            with.size(),
                            without.size(),
                            round(avgWith),
                            round(avgWithout),
                            liftPct(avgWith, avgWithout)));
        }
        signals.sort((a, b) -> Double.compare(Math.abs(b.liftPct()), Math.abs(a.liftPct())));
        return signals;
    }

    private static boolean containsAny(String t, String... needles) {
        for (String n : needles) {
            if (t.contains(n)) {
                return true;
            }
        }
        return false;
    }

    private static VideoMetric toMetric(Video v, VideoStats s) {
        double views = s.getViews() == null ? 0 : s.getViews();
        // avg_view_pct is stored as a 0–1 fraction; surface it as a 0–100 percentage.
        double retentionPct = s.getAvgViewPct() == null ? 0 : s.getAvgViewPct().doubleValue() * 100.0;
        double subs = s.getSubsGained() == null ? 0 : s.getSubsGained();
        return new VideoMetric(v.getTitle(), views, retentionPct, subs, v.getDurationSeconds());
    }

    private static double avg(
            List<VideoMetric> list, java.util.function.ToDoubleFunction<VideoMetric> field) {
        return list.isEmpty() ? 0 : list.stream().mapToDouble(field).average().orElse(0);
    }

    private static double liftPct(double value, double baseline) {
        if (baseline == 0) {
            return 0;
        }
        return round((value - baseline) / baseline * 100.0);
    }

    private static double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
