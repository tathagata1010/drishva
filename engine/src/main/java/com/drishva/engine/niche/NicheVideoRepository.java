package com.drishva.engine.niche;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NicheVideoRepository extends JpaRepository<NicheVideo, UUID> {

    Optional<NicheVideo> findByCreatorIdAndYoutubeVideoId(UUID creatorId, String youtubeVideoId);

    List<NicheVideo> findByCreatorId(UUID creatorId);

    long countByCreatorId(UUID creatorId);

    void deleteByCreatorId(UUID creatorId);
}
