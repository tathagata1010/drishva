package com.drishva.engine.ingestion;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * A creator's video, ingested from the YouTube Data API. Maps to the {@code videos} table; unique on
 * (creator_id, youtube_video_id) so re-ingestion is idempotent.
 */
@Entity
@Table(name = "videos")
@Getter
@Setter
@NoArgsConstructor
public class Video {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "creator_id", nullable = false)
    private UUID creatorId;

    @Column(name = "youtube_video_id", nullable = false)
    private String youtubeVideoId;

    private String title;

    @Column(columnDefinition = "text")
    private String description;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "duration_seconds")
    private Integer durationSeconds;

    @Column(name = "thumbnail_url")
    private String thumbnailUrl;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String raw;

    /** Best-effort transcript of the spoken content (public captions). Null when unavailable. */
    @Column(columnDefinition = "text")
    private String transcript;

    /** Timestamped transcript chunks [{start,end,text}] as JSON, for retention/topic-time analysis. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "transcript_chunks", columnDefinition = "jsonb")
    private String transcriptChunks;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}
