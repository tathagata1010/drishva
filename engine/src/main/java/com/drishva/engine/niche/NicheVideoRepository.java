package com.drishva.engine.niche;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface NicheVideoRepository extends JpaRepository<NicheVideo, UUID> {

    Optional<NicheVideo> findByCreatorIdAndYoutubeVideoId(UUID creatorId, String youtubeVideoId);

    List<NicheVideo> findByCreatorId(UUID creatorId);

    long countByCreatorId(UUID creatorId);

    // Bulk delete executes immediately, so a fresh-snapshot re-insert in the same transaction does
    // not collide with stale rows under Hibernate's insert-before-delete flush ordering.
    @Modifying
    @Query("delete from NicheVideo n where n.creatorId = :creatorId")
    void deleteByCreatorId(UUID creatorId);
}
