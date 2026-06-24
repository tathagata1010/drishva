package com.drishva.engine.memory;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Links a video to an inferred theme with a confidence (0–1). Low-confidence tags are filtered out
 * before they feed correlations. Maps to {@code video_topics} (composite PK video_id, topic_id).
 */
@Entity
@Table(name = "video_topics")
@IdClass(VideoTopicId.class)
@Getter
@Setter
@NoArgsConstructor
public class VideoTopic {

    @Id
    @Column(name = "video_id")
    private UUID videoId;

    @Id
    @Column(name = "topic_id")
    private UUID topicId;

    @Column(nullable = false)
    private BigDecimal confidence;
}
