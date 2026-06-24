package com.drishva.engine.ingestion;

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
 * Per-video performance metrics from the YouTube Analytics API. Maps to {@code video_stats}.
 *
 * <p>V0 populates the targeted-query metrics; {@code impressions}/{@code ctr} (reach reports) and
 * the retention curve / traffic-source JSON are left for a later Reporting-API PR.
 *
 * <p>{@code avgViewPct} is stored as a fraction (0–1) to match the column scale and {@code ctr}.
 */
@Entity
@Table(name = "video_stats")
@Getter
@Setter
@NoArgsConstructor
public class VideoStats {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "video_id", nullable = false)
    private UUID videoId;

    private Long views;

    @Column(name = "avg_view_pct")
    private BigDecimal avgViewPct;

    @Column(name = "avg_view_seconds")
    private Integer avgViewSeconds;

    @Column(name = "subs_gained")
    private Integer subsGained;

    @Column(name = "captured_at", nullable = false)
    private Instant capturedAt = Instant.now();
}
