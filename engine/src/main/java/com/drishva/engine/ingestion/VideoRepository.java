package com.drishva.engine.ingestion;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VideoRepository extends JpaRepository<Video, UUID> {

    Optional<Video> findByCreatorIdAndYoutubeVideoId(UUID creatorId, String youtubeVideoId);

    long countByCreatorId(UUID creatorId);
}
