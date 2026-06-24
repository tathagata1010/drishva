package com.drishva.engine.auth;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CreatorRepository extends JpaRepository<Creator, UUID> {

    Optional<Creator> findByGoogleSub(String googleSub);
}
