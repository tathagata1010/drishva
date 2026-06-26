package com.drishva.engine.niche;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A public video discovered in the creator's niche — either via YouTube Search on the creator's own
 * themes ({@code source = "search"}) or from an explicit competitor seed channel ({@code "seed"}).
 *
 * <p>These rows are the "audience reality" benchmark the Diagnosis compares the creator against:
 * what the niche rewards, and which videos are outliers ({@code outlierRatio} = views / niche
 * median). Maps to {@code niche_videos}; unique per (creator_id, youtube_video_id).
 */
@Entity
@Table(name = "niche_videos")
@Getter
@Setter
@NoArgsConstructor
public class NicheVideo {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "creator_id", nullable = false)
    private UUID creatorId;

    @Column(nullable = false)
    private String source;

    private String query;

    @Column(name = "youtube_video_id", nullable = false)
    private String youtubeVideoId;

    @Column(name = "channel_id")
    private String channelId;

    @Column(name = "channel_title")
    private String channelTitle;

    private String title;

    @Column(columnDefinition = "text")
    private String description;

    /** Best-effort transcript of the spoken content (public captions). Null when unavailable. */
    @Column(columnDefinition = "text")
    private String transcript;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "duration_seconds")
    private Integer durationSeconds;

    private Long views;

    private Long likes;

    private Long comments;

    @Column(name = "outlier_ratio")
    private BigDecimal outlierRatio;

    @Column(name = "captured_at", nullable = false)
    private Instant capturedAt = Instant.now();
}
