package com.drishva.engine.diagnosis;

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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * A stored, versioned Creator Diagnosis — the heart of the product (docs/CREATOR_DIAGNOSIS.md §8).
 *
 * <p>{@code body} holds the full three-part artifact + hypotheses as JSON; {@code blindSpot} is the
 * single payload statement, denormalised for quick listing. Each (re)generation increments {@code
 * version} so the creator can watch the system learn over time. Maps to the {@code diagnoses} table.
 */
@Entity
@Table(name = "diagnoses")
@Getter
@Setter
@NoArgsConstructor
public class Diagnosis {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "creator_id", nullable = false)
    private UUID creatorId;

    @Column(nullable = false)
    private int version;

    @Column(name = "blind_spot", columnDefinition = "text")
    private String blindSpot;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String body;

    @Column(name = "generated_at", nullable = false, updatable = false)
    private Instant generatedAt = Instant.now();
}
