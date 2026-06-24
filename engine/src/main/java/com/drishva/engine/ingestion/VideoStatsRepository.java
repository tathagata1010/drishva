package com.drishva.engine.ingestion;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VideoStatsRepository extends JpaRepository<VideoStats, UUID> {

    Optional<VideoStats> findFirstByVideoIdOrderByCapturedAtDesc(UUID videoId);

    long countByVideoIdIn(java.util.Collection<UUID> videoIds);
}
