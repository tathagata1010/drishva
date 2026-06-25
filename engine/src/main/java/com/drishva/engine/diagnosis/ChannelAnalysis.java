package com.drishva.engine.diagnosis;

import java.util.List;

/**
 * Deterministic, evidence-grade summary of a creator's channel: the channel-wide baseline plus how
 * each content theme performs relative to it. This is the analytical substrate the LLM turns into a
 * {@link com.drishva.engine.diagnosis.DiagnosisService Creator Diagnosis}.
 *
 * <p>All correlations here are computed in Java (not by the model) so every downstream claim is
 * traceable to real numbers — the moat is the subtraction, not the prose. See
 * docs/CREATOR_DIAGNOSIS.md §5 (evidence requirements).
 */
public record ChannelAnalysis(
        String channelTitle,
        int totalVideos,
        int analyzedVideos,
        boolean thinData,
        Baseline baseline,
        List<ThemeCorrelation> themes,
        List<VideoSummary> topVideos,
        List<VideoSummary> bottomVideos,
        List<TitleSignal> titleSignals) {

    /** Channel-wide averages across every video that has analytics. */
    public record Baseline(double avgViews, double avgRetentionPct, double avgSubsGained) {}

    /**
     * One theme's performance versus the channel baseline. Lift values are percentages: {@code +32}
     * means "32% above the creator's own average". Sample size gates whether a theme is trustworthy
     * enough to feed a claim.
     */
    public record ThemeCorrelation(
            String label,
            int sampleSize,
            double avgViews,
            double avgRetentionPct,
            double avgSubsGained,
            double viewsLiftPct,
            double retentionLiftPct,
            double subsLiftPct) {}

    /** A single notable video (best/worst performer). */
    public record VideoSummary(String title, double views, double retentionPct) {}

    /**
     * How a title pattern (e.g. contains a question mark / number) correlates with views: average
     * views for titles that match vs. those that don't, and the lift between them.
     */
    public record TitleSignal(
            String pattern,
            int withCount,
            int withoutCount,
            double avgViewsWith,
            double avgViewsWithout,
            double liftPct) {}
}
