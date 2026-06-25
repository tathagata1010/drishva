# Features

> **Living catalog — full-scope product.** Every feature below is committed scope; nothing is cut.
> Status legend: `[ ]` planned · `[~]` in progress · `[x]` done.
> Phase tags are **build order**, not scope reduction: **P0** (foundation: Connect → Diagnosis) ·
> **P1** (understand → recommend) · **P2** (generate the whole package) · **P3** (autonomous + learning).
> We build foundation-first because every later capability depends on the diagnosis layer.

---

## 0. Platform & Foundation

| | Feature | Phase | Notes |
|--|---------|-------|-------|
| [ ] | Google OAuth sign-in + scope authorization | P0 | `youtube.readonly`, `yt-analytics.readonly` |
| [ ] | Token storage + automatic refresh | P0 | Secret Manager for client secret |
| [ ] | Multi-tenant data isolation (per creator) | P0 | every table keyed by creator/tenant |
| [ ] | Async job system (`jobs` table, retries, backoff) | P0 | workflow engine; becomes Kafka later |
| [ ] | Spring Scheduler workflow runner (chained job steps) | P0 | every feature is a workflow |
| [ ] | Observability (logs, traces, job dashboards) | P3 | |
| [ ] | Billing / subscriptions | P3 | pricing deferred |
| [ ] | Event-sourced profiles (projections over event log) | P3 | time-travel + replayable insights |

---

## 1. Creator Intelligence (the wedge + the moat)

| | Feature | Phase | Notes |
|--|---------|-------|-------|
| [ ] | Channel ingestion (metadata, country, topics) | P0 | |
| [ ] | Video ingestion (titles, descriptions, tags, thumbnails, duration, publish time) | P0 | |
| [ ] | Transcript ingestion | P0 | captions API; ASR fallback = open question |
| [ ] | Core analytics ingestion (views, CTR, retention, traffic, subs gained) | P0 | OAuth-gated |
| [ ] | Creator Brain v0 (single profile doc) | P0 | JSONB snapshot for prompting |
| [ ] | Structured `creator_facts` store (fact/value/confidence/source) | P0 | agent-reasonable; learning loop writes here |
| [ ] | Embeddings (pgvector) for videos/transcripts/comments | P0 | semantic recall / RAG |
| [ ] | **Voice fingerprint** (tone, structure, humor placement from transcripts) | P1 | reverse-engineer the creator's voice so outputs sound authentic |
| [ ] | Intent questionnaire capture | P0 | goal, business, constraints, boundaries, competitors, self-assessment |
| [ ] | **Topic/theme taxonomy pipeline** (multi-label, stable, confidence-scored) | P0 | the foundational effort — every insight depends on it |
| [ ] | Counterfactual / confounder adjustment in claims | P0 | recency, thumbnail, promotion, timing |
| [ ] | **Creator Diagnosis** (think-vs-data gap, one blind spot) | P0 | the heart — see CREATOR_DIAGNOSIS.md |
| [ ] | Stored versioned `diagnoses` artifact | P0 | bridge into Feedback Engine |
| [ ] | CreatorKnowledgeGraph (`kg_node`/`kg_edge`, relational) | P1 | seed edges: Creator→Video→Topic, Audience, Competitor |
| [ ] | `predictions` table (record predictions for later eval) | P1 | feedback-loop seam |
| [ ] | Comment ingestion + analysis | P2 | |
| [ ] | Retention-curve analysis (drop-off points) | P2 | |
| [ ] | Five-profile split (Creator/Audience/Competitor/Content/Performance) | P2 | |
| [ ] | Attribution engine ("why did this work/fail") | P2 | core IP; confounder-aware |
| [ ] | Content-gap finder | P2 | |

---

## 2. Idea Engine

| | Feature | Phase | Notes |
|--|---------|-------|-------|
| [ ] | **Hypothesis Engine** (claim + confidence + evidence + suggested test) | P1 | bets, not bare recs; records predictions |
| [ ] | **Producer interview** (per-idea Q&A: audience, format, core value; voice-note input) | P1 | structured elicitation grounds ideation and prevents hallucination |
| [ ] | Video idea generation grounded in creator data | P1 | cites their own data as evidence |
| [ ] | Title option generation (2–5 options, ranked by SEO + CTR probability) | P1 | |
| [ ] | Idea validation / scoring against history | P2 | "this matches your top-CTR pattern" |
| [ ] | Thumbnail concept generation | P2 | |
| [ ] | Trend detection + trend-matched ideas | P2 | |

---

## 3. Script Engine

| | Feature | Phase | Notes |
|--|---------|-------|-------|
| [ ] | Hook generation in creator's style | P2 | grounded in the voice fingerprint |
| [ ] | Full script generation (80% draft, light human edit) | P2 | built full-scope; gap-driven, not commodity |
| [ ] | Storyboard generation | P2 | |

---

## 4. Competitor Intelligence

| | Feature | Phase | Notes |
|--|---------|-------|-------|
| [ ] | Competitor seed list (from onboarding) | P1 | |
| [ ] | Public competitor stats ingestion | P2 | public-only data limits apply |
| [ ] | Competitor monitoring / alerts ("X is stealing views") | P2 | |
| [ ] | **Niche outlier detection** (decode 2x–200x videos: hooks, titles, mechanisms) | P2 | the "audience reality" corpus — what the algorithm rewards in-niche *now* |
| [ ] | Competitive positioning inference | P3 | |

---

## 5. Autonomous Workflows (the "growth agent")

| | Feature | Phase | Notes |
|--|---------|-------|-------|
| [ ] | Daily: check trends + competitors + my channel | P3 | |
| [ ] | Daily: suggest 3 videos + outlines | P3 | |
| [ ] | Daily: generate thumbnails + publishing package | P3 | |
| [ ] | Publishing integration (draft to YouTube) | P3 | |
| [ ] | Post-publish outcome ingestion → Learning loop | P3 | closes the loop |

---

## 5b. Feedback Engine (the learning loop — AI assistant → AI learning system)

| | Feature | Phase | Notes |
|--|---------|-------|-------|
| [ ] | Record predictions (CTR/retention/idea) at generation time | P1 | seam only; cheap |
| [ ] | Compare prediction vs actual after publish | P3 | core of the loop |
| [ ] | Update `creator_facts` confidence/values from outcomes | P3 | compounding moat |
| [ ] | Knowledge-graph enrichment from outcomes | P3 | |

---

## 6. Cross-cutting principles (apply to every feature)

- **Every output cites the creator's own data as evidence.**
- **Niche-agnostic at the data layer** — never hardcode finance/gaming/education.
- **LLM behind an interface** — provider-swappable.
- **Insight depth drives generation** — over-invest in analysis (the moat); generation is full-scope but always gap-driven, never commodity.
