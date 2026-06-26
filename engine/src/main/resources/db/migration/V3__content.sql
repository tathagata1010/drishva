-- Deep-content layer for the Creator Diagnosis: store actual video content (transcripts) and richer
-- metadata so the diagnosis reasons about hooks, structure and substance — not just titles.
-- Transcripts are fetched best-effort from the public watch-page feed (docs/CREATOR_DIAGNOSIS.md §6,
-- docs/FEATURES.md §1 voice fingerprint). NULL when a video has no captions or fetch fails.

ALTER TABLE videos ADD COLUMN transcript TEXT;

ALTER TABLE niche_videos ADD COLUMN description TEXT;
ALTER TABLE niche_videos ADD COLUMN transcript TEXT;
