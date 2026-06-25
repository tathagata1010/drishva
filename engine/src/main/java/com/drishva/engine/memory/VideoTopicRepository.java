package com.drishva.engine.memory;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VideoTopicRepository extends JpaRepository<VideoTopic, VideoTopicId> {

    boolean existsByVideoId(java.util.UUID videoId);

    List<VideoTopic> findByVideoIdIn(Collection<UUID> videoIds);
}
