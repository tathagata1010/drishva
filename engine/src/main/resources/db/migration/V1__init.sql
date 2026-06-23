-- Drishva V0 schema.
-- Maps to docs/ARCHITECTURE.md (memory, workflow, feedback) and docs/CREATOR_DIAGNOSIS.md.
-- Niche-agnostic by design: no hardcoded content categories — the creator's own data defines the niche.

CREATE EXTENSION IF NOT EXISTS vector;

-- ── Creators ──────────────────────────────────────────────────────────────────
CREATE TABLE creators (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    google_sub    TEXT UNIQUE,                       -- Google account subject (OAuth)
    email         TEXT,
    channel_id    TEXT UNIQUE,
    channel_title TEXT,
    intent        JSONB,                             -- onboarding questionnaire (stated intent)
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- ── OAuth tokens ──────────────────────────────────────────────────────────────
-- NOTE: production stores these encrypted / via Secret Manager. Plain columns are a V0 seam only.
CREATE TABLE oauth_tokens (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    creator_id    UUID NOT NULL REFERENCES creators(id) ON DELETE CASCADE,
    provider      TEXT NOT NULL DEFAULT 'google',
    refresh_token TEXT,
    scope         TEXT,
    expires_at    TIMESTAMPTZ,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_oauth_tokens_creator ON oauth_tokens(creator_id);

-- ── Videos + analytics (ingestion) ───────────────────────────────────────────
CREATE TABLE videos (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    creator_id       UUID NOT NULL REFERENCES creators(id) ON DELETE CASCADE,
    youtube_video_id TEXT NOT NULL,
    title            TEXT,
    description      TEXT,
    published_at     TIMESTAMPTZ,
    duration_seconds INT,
    thumbnail_url    TEXT,
    raw              JSONB,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (creator_id, youtube_video_id)
);
CREATE INDEX idx_videos_creator ON videos(creator_id);

CREATE TABLE video_stats (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    video_id         UUID NOT NULL REFERENCES videos(id) ON DELETE CASCADE,
    views            BIGINT,
    impressions      BIGINT,
    ctr              NUMERIC(6,4),                   -- thumbnail impressions click-through rate
    avg_view_pct     NUMERIC(6,4),                   -- average percentage of video viewed
    avg_view_seconds INT,
    subs_gained      INT,
    retention        JSONB,                          -- retention curve
    traffic_sources  JSONB,
    captured_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_video_stats_video ON video_stats(video_id);

-- ── Topic / theme taxonomy (the real V0 engineering effort) ──────────────────
CREATE TABLE topics (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    creator_id UUID REFERENCES creators(id) ON DELETE CASCADE,  -- null = shared/global taxonomy
    slug       TEXT NOT NULL,
    label      TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (creator_id, slug)
);

CREATE TABLE video_topics (
    video_id   UUID NOT NULL REFERENCES videos(id) ON DELETE CASCADE,
    topic_id   UUID NOT NULL REFERENCES topics(id) ON DELETE CASCADE,
    confidence NUMERIC(4,3) NOT NULL DEFAULT 1.0,    -- low-confidence tags don't feed correlations
    PRIMARY KEY (video_id, topic_id)
);

-- ── Creator Brain: structured facts (agent-reasonable) ───────────────────────
CREATE TABLE creator_facts (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    creator_id UUID NOT NULL REFERENCES creators(id) ON DELETE CASCADE,
    fact_type  TEXT NOT NULL,                        -- e.g. best_hook, avg_retention, top_topic
    fact_value TEXT NOT NULL,
    confidence NUMERIC(4,3) NOT NULL DEFAULT 0.5,
    source     TEXT,                                 -- job/analysis provenance
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_creator_facts_creator ON creator_facts(creator_id);
CREATE INDEX idx_creator_facts_type ON creator_facts(creator_id, fact_type);

-- ── Embeddings (semantic recall / RAG via pgvector) ──────────────────────────
CREATE TABLE video_embeddings (
    video_id   UUID PRIMARY KEY REFERENCES videos(id) ON DELETE CASCADE,
    embedding  vector(1536),
    model      TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- ── Creator Knowledge Graph (relational, not Neo4j) ──────────────────────────
CREATE TABLE kg_node (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    creator_id UUID NOT NULL REFERENCES creators(id) ON DELETE CASCADE,
    node_type  TEXT NOT NULL,    -- Creator|Audience|Competitor|Video|Topic|Hook|Format|Insight
    ref_id     UUID,             -- FK into the concrete table when applicable
    label      TEXT,
    attrs      JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_kg_node_creator ON kg_node(creator_id, node_type);

CREATE TABLE kg_edge (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    creator_id UUID NOT NULL REFERENCES creators(id) ON DELETE CASCADE,
    from_node  UUID NOT NULL REFERENCES kg_node(id) ON DELETE CASCADE,
    to_node    UUID NOT NULL REFERENCES kg_node(id) ON DELETE CASCADE,
    edge_type  TEXT NOT NULL,
    weight     NUMERIC,
    attrs      JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_kg_edge_creator ON kg_edge(creator_id);
CREATE INDEX idx_kg_edge_from ON kg_edge(from_node);
CREATE INDEX idx_kg_edge_to ON kg_edge(to_node);

-- ── Diagnoses (the heart — stored, versioned) ────────────────────────────────
CREATE TABLE diagnoses (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    creator_id   UUID NOT NULL REFERENCES creators(id) ON DELETE CASCADE,
    version      INT NOT NULL DEFAULT 1,
    blind_spot   TEXT,
    body         JSONB,                              -- the three parts + evidence
    generated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_diagnoses_creator ON diagnoses(creator_id);

-- ── Predictions (feedback-loop seam) ─────────────────────────────────────────
CREATE TABLE predictions (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    creator_id       UUID NOT NULL REFERENCES creators(id) ON DELETE CASCADE,
    diagnosis_id     UUID REFERENCES diagnoses(id) ON DELETE SET NULL,
    subject_type     TEXT NOT NULL,                  -- title|idea|thumbnail|hypothesis
    subject_ref      TEXT,
    predicted_metric TEXT,
    predicted_value  NUMERIC,
    model_version    TEXT,
    actual_value     NUMERIC,                        -- filled by feedback after publish
    evaluated_at     TIMESTAMPTZ,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_predictions_creator ON predictions(creator_id);

-- ── Jobs (workflow engine; the future Kafka spine) ───────────────────────────
CREATE TABLE jobs (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    type        TEXT NOT NULL,
    payload     JSONB,
    status      TEXT NOT NULL DEFAULT 'PENDING',
    attempts    INT NOT NULL DEFAULT 0,
    next_run_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_error  TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_jobs_due ON jobs(status, next_run_at);
