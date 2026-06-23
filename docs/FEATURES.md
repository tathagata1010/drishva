# Features

> **Living catalog.** Status legend: `[ ]` planned · `[~]` in progress · `[x]` done.
> Version tags: **V0** (validation: Connect → One Report) · **V1** (MVP) · **V2** (deepen) ·
> **V3** (autonomous). Move items between versions freely as we learn.

---

## 0. Platform & Foundation

| | Feature | Version | Notes |
|--|---------|---------|-------|
| [ ] | Google OAuth sign-in + scope authorization | V0 | `youtube.readonly`, `yt-analytics.readonly` |
| [ ] | Token storage + automatic refresh | V0 | Secret Manager for client secret |
| [ ] | Multi-tenant data isolation (per creator) | V0 | every table keyed by creator/tenant |
| [ ] | Async job system (`jobs` table, retries, backoff) | V0 | workflow engine; becomes Kafka later |
| [ ] | Spring Scheduler workflow runner (chained job steps) | V0 | every feature is a workflow |
| [ ] | Observability (logs, traces, job dashboards) | V2 | |
| [ ] | Billing / subscriptions | V2 | pricing deferred |
| [ ] | Event-sourced profiles (projections over event log) | V3 | time-travel + replayable insights |

---

## 1. Creator Intelligence (the wedge + the moat)

| | Feature | Version | Notes |
|--|---------|---------|-------|
| [ ] | Channel ingestion (metadata, country, topics) | V0 | |
| [ ] | Video ingestion (titles, descriptions, tags, thumbnails, duration, publish time) | V0 | |
| [ ] | Transcript ingestion | V0 | captions API; ASR fallback = open question |
| [ ] | Core analytics ingestion (views, CTR, retention, traffic, subs gained) | V0 | OAuth-gated |
| [ ] | Creator Brain v0 (single profile doc) | V0 | JSONB snapshot for prompting |
| [ ] | Structured `creator_facts` store (fact/value/confidence/source) | V0 | agent-reasonable; learning loop writes here |
| [ ] | Embeddings (pgvector) for videos/transcripts/comments | V0 | semantic recall / RAG |
| [ ] | Intent questionnaire capture | V0 | goal, business, constraints, boundaries, competitors, self-assessment |
| [ ] | **Topic/theme taxonomy pipeline** (multi-label, stable, confidence-scored) | V0 | the real V0 effort — every insight depends on it |
| [ ] | Counterfactual / confounder adjustment in claims | V0 | recency, thumbnail, promotion, timing |
| [ ] | **Creator Diagnosis** (think-vs-data gap, one blind spot) | V0 | the heart — see CREATOR_DIAGNOSIS.md |
| [ ] | Stored versioned `diagnoses` artifact | V0 | bridge into Feedback Engine |
| [ ] | CreatorKnowledgeGraph (`kg_node`/`kg_edge`, relational) | V1 | seed edges: Creator→Video→Topic, Audience, Competitor |
| [ ] | `predictions` table (record predictions for later eval) | V1 | feedback-loop seam |
| [ ] | Comment ingestion + analysis | V2 | |
| [ ] | Retention-curve analysis (drop-off points) | V2 | |
| [ ] | Five-profile split (Creator/Audience/Competitor/Content/Performance) | V2 | |
| [ ] | Attribution engine ("why did this work/fail") | V2 | core IP; confounder-aware |
| [ ] | Content-gap finder | V2 | |

---

## 2. Idea Engine

| | Feature | Version | Notes |
|--|---------|---------|-------|
| [ ] | **Hypothesis Engine** (claim + confidence + evidence + suggested test) | V1 | bets, not bare recs; records predictions |
| [ ] | Video idea generation grounded in creator data | V1 | cites their own data as evidence |
| [ ] | Title option generation | V1 | |
| [ ] | Idea validation / scoring against history | V2 | "this matches your top-CTR pattern" |
| [ ] | Thumbnail concept generation | V2 | |
| [ ] | Trend detection + trend-matched ideas | V2 | |

---

## 3. Script Engine

| | Feature | Version | Notes |
|--|---------|---------|-------|
| [ ] | Hook generation in creator's style | V2 | deprioritized — AI scripts aren't differentiating |
| [ ] | Full script generation | V2 | |
| [ ] | Storyboard generation | V2 | |

---

## 4. Competitor Intelligence

| | Feature | Version | Notes |
|--|---------|---------|-------|
| [ ] | Competitor seed list (from onboarding) | V1 | |
| [ ] | Public competitor stats ingestion | V2 | public-only data limits apply |
| [ ] | Competitor monitoring / alerts ("X is stealing views") | V2 | |
| [ ] | Competitive positioning inference | V3 | |

---

## 5. Autonomous Workflows (the "growth agent")

| | Feature | Version | Notes |
|--|---------|---------|-------|
| [ ] | Daily: check trends + competitors + my channel | V3 | |
| [ ] | Daily: suggest 3 videos + outlines | V3 | |
| [ ] | Daily: generate thumbnails + publishing package | V3 | |
| [ ] | Publishing integration (draft to YouTube) | V3 | |
| [ ] | Post-publish outcome ingestion → Learning loop | V3 | closes the loop |

---

## 5b. Feedback Engine (the learning loop — AI assistant → AI learning system)

| | Feature | Version | Notes |
|--|---------|---------|-------|
| [ ] | Record predictions (CTR/retention/idea) at generation time | V1 | seam only; cheap |
| [ ] | Compare prediction vs actual after publish | V3 | core of the loop |
| [ ] | Update `creator_facts` confidence/values from outcomes | V3 | compounding moat |
| [ ] | Knowledge-graph enrichment from outcomes | V3 | |

---

## 6. Cross-cutting principles (apply to every feature)

- **Every output cites the creator's own data as evidence.**
- **Niche-agnostic at the data layer** — never hardcode finance/gaming/education.
- **LLM behind an interface** — provider-swappable.
- **Insight depth > generation breadth** — over-invest in analysis (the moat), ship generation lean.
