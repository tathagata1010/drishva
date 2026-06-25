package com.drishva.engine.niche;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads the stored {@link NicheVideo} rows for a creator and summarises them into a {@link
 * NicheAnalysis} — niche median/max views and the top outliers — for the Diagnosis prompt.
 */
@Service
public class NicheAnalyzer {

    private final NicheVideoRepository nicheVideoRepository;
    private final int topOutliers;

    public NicheAnalyzer(
            NicheVideoRepository nicheVideoRepository,
            @org.springframework.beans.factory.annotation.Value("${drishva.niche.top-outliers:8}")
                    int topOutliers) {
        this.nicheVideoRepository = nicheVideoRepository;
        this.topOutliers = topOutliers;
    }

    @Transactional(readOnly = true)
    public NicheAnalysis analyze(UUID creatorId) {
        List<NicheVideo> videos = nicheVideoRepository.findByCreatorId(creatorId);
        List<Long> views =
                videos.stream().map(NicheVideo::getViews).filter(v -> v != null).sorted().toList();

        if (views.isEmpty()) {
            return new NicheAnalysis(0, 0, 0, List.of());
        }

        double median =
                views.size() % 2 == 1
                        ? views.get(views.size() / 2)
                        : (views.get(views.size() / 2 - 1) + views.get(views.size() / 2)) / 2.0;
        double max = views.get(views.size() - 1);

        List<NicheAnalysis.Outlier> outliers =
                videos.stream()
                        .filter(v -> v.getViews() != null)
                        .sorted(Comparator.comparingLong(NicheVideo::getViews).reversed())
                        .limit(topOutliers)
                        .map(
                                v ->
                                        new NicheAnalysis.Outlier(
                                                v.getTitle(),
                                                v.getChannelTitle(),
                                                v.getViews(),
                                                v.getOutlierRatio() == null ? 0 : v.getOutlierRatio().doubleValue(),
                                                v.getSource(),
                                                v.getDurationSeconds()))
                        .toList();

        return new NicheAnalysis(views.size(), median, max, outliers);
    }
}
