package com.drishva.engine.niche;

import java.util.List;

/**
 * The niche / competitor benchmark fed into the Creator Diagnosis — the "audience reality" the
 * creator is measured against. Derived from {@link NicheVideo} rows (search + seed). The LLM uses
 * the outlier titles to decode the hooks/title mechanisms the niche currently rewards and compares
 * them to the creator's own patterns (docs/CREATOR_DIAGNOSIS.md §0, docs/FEATURES.md §4).
 */
public record NicheAnalysis(
        int sampleSize, double medianViews, double maxViews, List<Outlier> outliers) {

    /** A standout niche video: how far above the niche median it landed, and who made it. */
    public record Outlier(
            String title,
            String channelTitle,
            long views,
            double outlierRatio,
            String source,
            Integer durationSeconds) {}
}
