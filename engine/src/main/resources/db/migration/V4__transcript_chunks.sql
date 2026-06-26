-- Timestamped transcript chunks for the creator's own videos (official Captions API).
-- Stored as [{start,end,text}] JSON to power retention-drop / topic-timing analysis later
-- (docs/CREATOR_DIAGNOSIS.md §6). The flat `videos.transcript` (V3) keeps the joined plain text.

ALTER TABLE videos ADD COLUMN transcript_chunks JSONB;
