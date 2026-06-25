-- Niche / competitor signal for the Creator Diagnosis.
-- Stores public videos discovered in the creator's niche (via YouTube Search on their own themes)
-- and from explicit competitor seed channels. These establish the "audience reality" the creator is
-- measured against (docs/CREATOR_DIAGNOSIS.md §0, docs/FEATURES.md §4 niche outlier detection).

CREATE TABLE niche_videos (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    creator_id       UUID NOT NULL REFERENCES creators(id) ON DELETE CASCADE,
    source           TEXT NOT NULL,                 -- 'search' | 'seed'
    query            TEXT,                          -- search term or seed channel reference
    youtube_video_id TEXT NOT NULL,
    channel_id       TEXT,
    channel_title    TEXT,
    title            TEXT,
    published_at     TIMESTAMPTZ,
    duration_seconds INT,
    views            BIGINT,
    likes            BIGINT,
    comments         BIGINT,
    outlier_ratio    NUMERIC(8,2),                  -- views / niche median (>= 2 == outlier)
    captured_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (creator_id, youtube_video_id)
);
CREATE INDEX idx_niche_videos_creator ON niche_videos(creator_id);
