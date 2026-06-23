# Architecture

> **Living document.** Update whenever an architectural decision changes. Each section notes
> whether it is **decided**, **proposed**, or **deferred**.

---

## 1. Guiding principle — modular monolith now, seams for services later

> **One deployable per concern, internally split into modules with clean boundaries, talking
> through interfaces — so any module can be extracted into its own service later without
> rewriting business logic.**

Monolith speed now + a clear extraction path when scale demands it. "Scale-agnostic" means
**scale-ready**, not scale-built. We do **not** build microservices, Kafka, or Kubernetes on day 1.

---

## 2. Why two stacks (the workload has two opposite shapes) — **decided**

| | **Web layer** | **Intelligence / ingestion layer** |
|---|---|---|
| Shape | request/response, latency-sensitive, IO-light | long-running, high-throughput, retry-heavy, scheduled |
| Examples | login, dashboard, view report, trigger job | pull 500 videos, quota-throttled analytics, build profiles, daily autonomous workflows, feedback stream |
| Scales by | horizontal stateless replicas | worker concurrency, queues, eventually stream processing |
| Best tool | **Next.js / Node** (great UI + AI streaming) | **JVM / Spring** (threading, schedulers, Kafka) |

A single-stack monolith forces one half onto the wrong runtime. The scalable + maintainable
end-state respects this split. Maintainability here = **stable boundaries + isolated blast
radius**, not "fewest languages."

---

## 3. End-state architecture (what we grow into)

```
        ┌──────────────┐
Browser │  Next.js     │  web + thin BFF (auth session, serve data, trigger jobs)
        │  (stateless) │  → scale = add replicas, trivial
        └──────┬───────┘
               │ REST (later: gRPC)
        ┌──────▼─────────────────────┐
        │  Intelligence Engine (JVM) │  ingestion · memory · analysis · planning · generation · feedback
        │  workflow engine + workers │  → scale = workers, partitions
        └──────┬─────────────────────┘
        ┌──────▼──────┐   ┌─────────┐   ┌──────────────┐
        │ Postgres    │   │  Redis  │   │   Kafka      │  ← added when feedback-loop
        │ + pgvector  │   │ queue/  │   │ (event spine)│     volume justifies it
        └─────────────┘   │ cache   │   └──────────────┘
                          └─────────┘
```

The boundary (**BFF ↔ engine**) is clean and stable. Each half scales on its own axis. A bug in
thumbnail generation can't take down login; the engine can redeploy 10×/day untouched by the web
layer.

---

## 4. Phased delivery (reconciles "fast MVP" with "real scale") — **decided**

### Phase 0 — V0 validation (Connect → One Report)
- Thinnest possible vertical slice: OAuth → ingestion → questionnaire → **one**
  [Creator Diagnosis](CREATOR_DIAGNOSIS.md). No ideas/titles/scripts.
- Same two-service shape as Phase 1, but only the modules needed for the report
  (`auth`, `ingestion`, `memory`, `analysis`, `workflow`, `api`).
- Goal is product validation, not completeness — prove the report lands before building the rest.

### Phase 1 — MVP
- **Next.js** app (frontend + thin API/BFF).
- **Spring Boot** intelligence engine (modular monolith) with the module seams below.
- **Postgres (+pgvector)** as the single store. **Redis** for the job queue.
- Two deployables, clean contract between them. Ship live, prove the "wow."

> Note: Phase 1 is intentionally two services because the contract between web and engine is the
> one boundary we're confident about. We do **not** split the engine internally yet.

### Phase 2 — harden the split
- Formalize the BFF ↔ engine API; proper Redis-backed queues; observability; CI/CD; staging env.

### Phase 3 — event spine
- Introduce **Kafka** when the feedback loop (published-video outcomes → learning → next idea)
  generates enough event volume. The Phase 1 `jobs` table is an event log in disguise; promoting
  it is mechanical. Extract the hottest module (ingestion) into its own service if needed.

**We never repaint — each phase promotes the previous phase's seams.**

---

## 5. Module seams (future service boundaries) — **decided**

These live inside the Spring Boot engine. Rule: **modules talk through service interfaces, never
reach into each other's tables.** The modules are named to mirror how an autonomous agent thinks:
`Data → Memory → Analysis → Plan → Generate`, with a feedback loop writing learning back into memory.

```
[auth]        Google OAuth, token storage + refresh, scope management
[ingestion]   YouTube Data + Analytics pull, quota mgmt, retries        ← async jobs
[memory]      facts, observations, embeddings, summaries, profile snapshots,
              **topic/theme taxonomy** (multi-label, stable), knowledge graph — the long-term
              moat store (profile-building lives here)
[analysis]    "why did my video fail", self-perception vs data gap, performance patterns,
              **counterfactual/confounder adjustment** (think like an analyst)
[planning]    what to make next, framed as **hypotheses/bets** (claim + confidence + evidence +
              suggested test), not bare recommendations — see CREATOR_DIAGNOSIS §4
[generation]  titles · scripts · (later) thumbnails — LLM orchestration / output
[feedback]    prediction vs reality after publish → writes learning back into [memory]
[workflow]    jobs table + Spring Scheduler — orchestrates every multi-step pipeline
[api]         REST surface consumed by the Next.js BFF
```

**Pipeline:**

```
ingestion → memory → analysis → planning → generation
               ▲                                  │
               └──────────── feedback ◄───────────┘   (after a video is published)
                       (all orchestrated by [workflow])
```

> Naming rationale (from review): agent-shaped names (`memory/analysis/planning/generation`)
> map cleanly onto how the autonomous V3 system reasons, so the module boundaries we draw now are
> the same ones the agent will use later. `[insight]→[analysis]`, `[profile]` folded into `[memory]`,
> `[generate]→[generation]`, idea-selection split out as `[planning]`.

---

## 6. Workflow engine + ingestion — the part that needs real care — **decided**

Everything else is CRUD + LLM calls. The genuine engineering risk is the async ingestion pipeline:
OAuth token refresh, YouTube **quota limits**, per-video analytics being quota-costed, partial
failures, retries.

### 6a. Workflow engine (not Kafka, not Temporal, not Airflow — yet)

**Every major feature is a workflow**, e.g.:

```
Connect channel → import videos → import analytics → build profile/memory → generate insights
```

So build a tiny, boring **workflow engine** from day 1: a Postgres `jobs` table + a Spring
Scheduler. No new infra.

```
jobs
  id
  type          e.g. IMPORT_VIDEOS, IMPORT_ANALYTICS, BUILD_PROFILE, GENERATE_INSIGHTS
  payload       JSONB
  status        PENDING | RUNNING | DONE | FAILED
  attempts
  next_run_at   for backoff / scheduling
  created_at / updated_at
```

- The Scheduler picks up due jobs, runs handlers, enqueues the next step in the chain.
- This is the part that later becomes **Kafka topics** (Phase 3) — mechanically.

### 6b. Ingestion specifics

- Token refresh, quota budgeting, incremental sync (don't re-pull unchanged videos), retries.
- **Open question:** full-history backfill vs. recent-N for per-video retention/traffic (each is
  quota-costed). See PRODUCT_PLAN open questions.

---

## 7. Data access reality (drives the data model) — **decided**

Two access levels, and **the entire moat lives behind OAuth**:

| Data | Public (channel URL + API key) | OAuth (creator authorizes) |
|---|---|---|
| Titles, descriptions, tags, thumbnails, video list | ✅ | ✅ |
| Public counts (views, likes, subs) | ✅ | ✅ |
| CTR / thumbnail impressions | ❌ | ✅ |
| Audience retention curves | ❌ | ✅ |
| Demographics (age/gender/geo) | ❌ | ✅ |
| Traffic sources | ❌ | ✅ |
| Subscribers gained/lost per video | ❌ | ✅ |
| Revenue / RPM | ❌ | ✅ (monetary scope) |

- Onboarding **step 1 is "Sign in with Google + authorize,"** not "paste a URL."
- Public path is only for **competitor** analysis (competitors won't authorize us).
- Scopes: `youtube.readonly`, `yt-analytics.readonly`. Defer
  `yt-analytics-monetary.readonly` (heavier OAuth verification).

---

## 8. Creator Brain & Memory — data model (v0) — **proposed**

The `[memory]` module owns this. Store the creator's intelligence in **three complementary forms** —
not one giant JSON blob:

### 8a. `creator_profile` (JSONB) — the fast snapshot
One document per creator, optimized for stuffing into an LLM prompt. Good enough for MVP generation.

### 8b. `creator_facts` (structured rows) — the agent-reasonable store
Discrete, queryable facts that future agents can reason over far more easily than a blob.

```
creator_facts
  id
  creator_id
  fact_type     e.g. best_hook, avg_retention, top_topic, audience_loves
  fact_value    e.g. "storytelling", "58%", "career growth", "personal stories"
  confidence    0..1  — how sure are we
  source        which job/analysis produced it (provenance)
  created_at
```

Why: agents (and the Feedback Engine) can update individual facts and their confidence over time,
instead of diffing a monolithic JSON document. Facts are the unit the learning loop writes to.

### 8c. Embeddings (pgvector) — semantic recall
Video/transcript/comment embeddings for similarity + RAG. No separate vector DB at MVP.

The five conceptual profiles (projected from facts + analytics):

```
Creator Profile      style, cadence, length, persona, goals, constraints
Audience Profile     demographics, interests, what they love/hate
Competitor Profile   seeded list + public stats + inferred positioning
Content Profile      topics, hooks, formats, thumbnail patterns
Performance Profile  CTR/retention/traffic patterns, what drives subs
```

Eventually (Phase 3) these become **projections over an event log** (event-sourced), giving
time-travel ("what did we know in March?") and replayable insights when the model improves.

---

## 9. CreatorKnowledgeGraph — first-class concept — **proposed**

Model relationships **explicitly**, not buried in embeddings. **Not Neo4j** for MVP — a relational
edge model is enough and stays inside Postgres.

```
Creator
 ├── Audience
 ├── Competitor
 ├── Video
 ├── Topic
 ├── Hook
 ├── Format
 └── Insight
```

Relational backing (lives in `[memory]`):

```
kg_node   id, creator_id, node_type (Creator|Audience|Competitor|Video|Topic|Hook|Format|Insight),
          ref_id (FK into the concrete table when applicable), label, attrs JSONB
kg_edge   id, creator_id, from_node, to_node, edge_type, weight, attrs JSONB
```

Why: enables relational questions that embeddings answer poorly, e.g.

> "Which competitors are outperforming me on career-growth content among Indian viewers aged
> 25–35?"

MVP scope: stand up the `kg_node`/`kg_edge` tables and populate the obvious edges
(Creator→Video→Topic, Creator→Audience, Creator→Competitor). Deepen as analysis matures.

---

## 10. Feedback Engine — the learning loop (the real moat) — **proposed**

The difference between an **AI assistant** and an **AI learning system**:

```
Video published
     ↓
Performance collected (ingestion)
     ↓
Compare prediction vs reality        ← [feedback]
     ↓
Update creator_facts + confidence    → writes back into [memory]
```

- When `[planning]`/`[generation]` makes a suggestion (e.g. predicted CTR for a title style), record
  the **prediction**. After publish, `[ingestion]` collects the **actual** outcome; `[feedback]`
  compares and adjusts the relevant `creator_facts` confidence/values.
- This closes the loop (`… → Analytics → Learning → Next Idea`) and is what compounds into the
  impossible-to-replicate moat.
- **MVP stance:** the *loop runs* in V3, but build the **seam now** — a `predictions` table and a
  `[feedback]` module stub — so we start recording predictions from day 1 and have ground truth to
  learn from later.

```
predictions
  id, creator_id, subject_type (title|idea|thumbnail|…), subject_ref,
  predicted_metric, predicted_value, model_version, created_at
  actual_value, evaluated_at        ← filled in by [feedback] after publish
```

The **Creator Diagnosis** is the user-facing artifact that bundles the current blind spot +
hypotheses; it is **stored and versioned** so creators watch predictions get confirmed over time
(trust compounds → moat compounds). See [CREATOR_DIAGNOSIS.md](CREATOR_DIAGNOSIS.md) §8.

```
diagnoses
  id, creator_id, version, generated_at,
  blind_spot, body JSONB,            ← the three parts + evidence
  hypothesis_ids                     ← link to predictions
```

---

## 11. Cross-cutting decisions — **decided unless noted**

- **LLM:** single provider behind an `LlmClient` port. Never couple to a vendor. Swap freely.
- **Vector/RAG:** `pgvector` in Postgres — no separate vector DB to operate at MVP.
- **Secrets:** Google Secret Manager (OAuth client secret, LLM keys). Never in repo.
- **Config:** 12-factor; environment-driven.
- **Hosting:** Google Cloud (see [DEPLOYMENT.md](DEPLOYMENT.md)) — we need a GCP project anyway
  for the YouTube APIs + OAuth consent screen, so co-locating hosting is the clean choice.

---

## 12. Open architectural questions

- [ ] Backfill depth & quota strategy (full history vs recent-N for costed analytics).
- [ ] Transcript source: captions API vs. external ASR fallback when captions absent.
- [ ] Where competitor data inference lives (limited public-only data).
- [ ] When to event-source the profiles (Phase 3 trigger criteria).
- [ ] BFF ↔ engine auth (service token / mTLS / signed JWT).
