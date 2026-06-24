package com.drishva.engine.memory;

import org.springframework.data.jpa.repository.JpaRepository;

public interface VideoTopicRepository extends JpaRepository<VideoTopic, VideoTopicId> {

    boolean existsByVideoId(java.util.UUID videoId);
}
