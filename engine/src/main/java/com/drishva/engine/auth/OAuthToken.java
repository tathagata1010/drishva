package com.drishva.engine.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Stored OAuth credentials for a creator.
 *
 * <p>V0 stores the refresh token in a plain column; production encrypts it / uses Secret Manager
 * (see docs/ARCHITECTURE.md §7). Maps to the {@code oauth_tokens} table.
 */
@Entity
@Table(name = "oauth_tokens")
@Getter
@Setter
@NoArgsConstructor
public class OAuthToken {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "creator_id", nullable = false)
    private UUID creatorId;

    @Column(nullable = false)
    private String provider = "google";

    @Column(name = "refresh_token")
    private String refreshToken;

    private String scope;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
}
