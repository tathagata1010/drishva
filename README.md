# Creator AI OS

> **Working name — provisional.** A creator-centric "YouTube growth agent" that ingests a
> creator's channel, builds a per-creator intelligence layer ("Creator Brain"), and closes the
> loop: Research → Idea → Validation → Script → … → Analytics → Learning → Next Idea.

The platform is **creator-centric, not niche-centric**. It does not hardcode finance, gaming,
education, etc. The creator's own data teaches the system what niche they're in. The moat is the
**accumulated per-creator intelligence**, not the prompts.

---

## 📚 Living documents

These docs are **expected to evolve** as we build and brainstorm. Treat them as the source of
truth for direction, and update them whenever a decision changes.

| Doc | Purpose |
|-----|---------|
| [docs/PRODUCT_PLAN.md](docs/PRODUCT_PLAN.md) | Vision, target user, the closed loop, full-scope P0–P3 build roadmap, open questions |
| [docs/CREATOR_DIAGNOSIS.md](docs/CREATOR_DIAGNOSIS.md) | **The heart of the product** — exact spec of the **Creator Diagnosis** (what a creator sees after onboarding) |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Phased architecture (modular monolith → split → event spine), stacks, module seams, data model |
| [docs/FEATURES.md](docs/FEATURES.md) | Full feature catalog (committed full scope) with P0 / P1 / P2 / P3 build-order tags and status |
| [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md) | How & where we deploy — SaaS on Google Cloud from day 1 |

---

## 🎯 The one-paragraph thesis

Most AI tools stop at `Idea → Script`. We own the **entire loop** and accumulate per-creator
intelligence over time. After 6 months the system knows what gets this creator the highest CTR,
the highest retention, what their audience loves and hates, and which competitor is stealing their
views. That accumulated data becomes impossible to replicate — and it works across every niche
because the creator's own data defines the niche.

## 🧱 Stack at a glance (see ARCHITECTURE for the why)

- **Frontend / BFF:** Next.js + Tailwind
- **Intelligence Engine:** Spring Boot (Java/Kotlin) — ingestion, jobs, profiles, LLM orchestration
- **Data:** PostgreSQL + pgvector
- **Queue / cache:** Redis
- **Event spine (later):** Kafka
- **Hosting:** Google Cloud (Cloud Run + Cloud SQL + Memorystore + Secret Manager)
- **LLM:** single provider behind an `LlmClient` interface (swappable)

## 🚦 Status

- [x] Brainstorm & direction locked (creator-centric, 10K–100K beachhead)
- [x] Planning docs created
- [x] Creator Diagnosis spec written (the heart — P0 foundation)
- [ ] Spring Boot + Next.js scaffolds
- [ ] P0 vertical slice: OAuth → ingestion → questionnaire → **one Creator Diagnosis**
- [ ] Get ~20 beachhead-niche creators through P0 (validation gate)

> **Target user:** creators with **10K–100K subs, ≥1 year of consistent uploads, business intent.**
> See PRODUCT_PLAN for why.
>
> **Full scope, built foundation-first.** Drishva is the complete Creator AI OS — every function
> from diagnosis to autonomous agent is committed scope. **P0 = Connect → One Report** is the
> load-bearing foundation we build first; generation and autonomy layer on top of it.
