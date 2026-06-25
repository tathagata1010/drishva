package com.drishva.engine.diagnosis;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A recorded, falsifiable prediction emitted with a Diagnosis hypothesis — the seam into the
 * Feedback Engine (docs/CREATOR_DIAGNOSIS.md §4, docs/ARCHITECTURE.md §10).
 *
 * <p>At generation time we store the bet ({@code predictedMetric}/{@code predictedValue}); after the
 * creator publishes, a later job fills {@code actualValue}/{@code evaluatedAt} so trust compounds.
 * Maps to the {@code predictions} table.
 */
@Entity
@Table(name = "predictions")
@Getter
@Setter
@NoArgsConstructor
public class Prediction {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "creator_id", nullable = false)
    private UUID creatorId;

    @Column(name = "diagnosis_id")
    private UUID diagnosisId;

    /** What is being predicted: title | idea | thumbnail | hypothesis. */
    @Column(name = "subject_type", nullable = false)
    private String subjectType;

    @Column(name = "subject_ref", columnDefinition = "text")
    private String subjectRef;

    @Column(name = "predicted_metric")
    private String predictedMetric;

    @Column(name = "predicted_value")
    private BigDecimal predictedValue;

    @Column(name = "model_version")
    private String modelVersion;

    @Column(name = "actual_value")
    private BigDecimal actualValue;

    @Column(name = "evaluated_at")
    private Instant evaluatedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}
