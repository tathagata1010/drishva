package com.drishva.engine.memory;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TopicRepository extends JpaRepository<Topic, UUID> {

    Optional<Topic> findByCreatorIdAndSlug(UUID creatorId, String slug);

    List<Topic> findByCreatorId(UUID creatorId);
}
