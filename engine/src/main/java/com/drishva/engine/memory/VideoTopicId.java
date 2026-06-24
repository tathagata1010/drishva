package com.drishva.engine.memory;

import java.io.Serializable;
import java.util.UUID;

/** Composite key for {@link VideoTopic} (video_id, topic_id). */
public class VideoTopicId implements Serializable {

    private UUID videoId;
    private UUID topicId;

    public VideoTopicId() {}

    public VideoTopicId(UUID videoId, UUID topicId) {
        this.videoId = videoId;
        this.topicId = topicId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof VideoTopicId that)) {
            return false;
        }
        return java.util.Objects.equals(videoId, that.videoId)
                && java.util.Objects.equals(topicId, that.topicId);
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(videoId, topicId);
    }
}
